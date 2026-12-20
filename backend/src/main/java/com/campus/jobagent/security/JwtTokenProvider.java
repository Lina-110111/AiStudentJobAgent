package com.campus.jobagent.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

@Component
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long expireMinutes;
    private final String issuer;

    public JwtTokenProvider(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expire-minutes:720}") long expireMinutes,
            @Value("${app.jwt.issuer:ai-student-job-agent}") String issuer) {
        if (StringUtils.hasText(secret) && secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT_SECRET 长度至少为 32 字节");
        }
        this.secretKey = StringUtils.hasText(secret)
                ? Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))
                : null;
        this.expireMinutes = expireMinutes;
        this.issuer = issuer;
    }

    public boolean isConfigured() {
        return secretKey != null;
    }

    public String generateToken(Long userId, String username, String roleCode,
                                List<String> permissions) {
        List<String> roleCodes = StringUtils.hasText(roleCode)
                ? List.of(roleCode)
                : List.of();
        return buildToken(userId, username, roleCode, roleCodes, permissions, null);
    }

    public String generateTokenWithJti(Long userId, String username,
                                       List<String> roleCodes, String jti) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不能为空");
        }
        if (!StringUtils.hasText(username)) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new IllegalArgumentException("用户至少需要一个角色");
        }
        if (!StringUtils.hasText(jti) || jti.length() > 128) {
            throw new IllegalArgumentException("JWT ID 不能为空或过长");
        }
        List<String> safeRoleCodes = roleCodes.stream()
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (safeRoleCodes.isEmpty()) {
            throw new IllegalArgumentException("用户至少需要一个有效角色");
        }
        return buildToken(
                userId,
                username,
                safeRoleCodes.get(0),
                safeRoleCodes,
                List.of(),
                jti);
    }

    private String buildToken(Long userId, String username, String roleCode,
                              List<String> roleCodes, List<String> permissions,
                              String jti) {
        if (secretKey == null) {
            throw new IllegalStateException("JWT_SECRET 尚未配置，不能签发令牌");
        }
        Instant now = Instant.now();
        JwtBuilder builder = Jwts.builder()
                .issuer(issuer)
                .subject(username)
                .claim("userId", userId)
                .claim("roleCode", roleCode)
                .claim("roles", roleCodes == null ? List.of() : roleCodes)
                .claim("permissions", permissions == null ? List.of() : permissions)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expireMinutes, ChronoUnit.MINUTES)))
                .signWith(secretKey, Jwts.SIG.HS256);
        if (StringUtils.hasText(jti)) {
            builder.id(jti);
        }
        return builder.compact();
    }

    public boolean validate(String token) {
        if (secretKey == null || !StringUtils.hasText(token)) {
            return false;
        }
        try {
            Claims claims = parseClaims(token);
            return claims.get("tokenUse") == null;
        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public JwtPrincipal toPrincipal(Claims claims) {
        Number userId = claims.get("userId", Number.class);
        String roleCode = claims.get("roleCode", String.class);
        List<?> values = claims.get("roles", List.class);
        List<String> roleCodes = values == null
                ? List.of()
                : values.stream().map(String::valueOf).toList();
        if (roleCodes.isEmpty() && StringUtils.hasText(roleCode)) {
            roleCodes = List.of(roleCode);
        }
        return new JwtPrincipal(
                userId == null ? null : userId.longValue(),
                claims.getSubject(),
                roleCode,
                roleCodes,
                claims.getId());
    }

    public List<String> getPermissions(Claims claims) {
        List<?> values = claims.get("permissions", List.class);
        if (values == null) {
            return List.of();
        }
        return values.stream().map(String::valueOf).toList();
    }

    /**
     * 签发仅用于 WebSocket 握手的短期票据。
     *
     * <p>票据不含用户、角色或权限等授权依据。用户与 TokenSession 的绑定保存在服务端
     * Redis 记录中，握手还必须重新查询数据库。票据本身也不能作为普通 API 访问令牌。</p>
     */
    public IssuedWebSocketTicket generateWebSocketTicket(String ticketId, String purpose) {
        if (secretKey == null) {
            throw new IllegalStateException("JWT_SECRET 尚未配置，不能签发 WebSocket 票据");
        }
        if (!StringUtils.hasText(ticketId) || ticketId.length() > 128) {
            throw new IllegalArgumentException("WebSocket 票据 ID 不能为空或过长");
        }
        if (!StringUtils.hasText(purpose) || purpose.length() > 64) {
            throw new IllegalArgumentException("WebSocket 票据用途不能为空或过长");
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(60, ChronoUnit.SECONDS);
        String token = Jwts.builder()
                .issuer(issuer)
                .claim("tokenUse", "WEBSOCKET")
                .claim("ticketPurpose", purpose)
                .id(ticketId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
        return new IssuedWebSocketTicket(token, ticketId, purpose, expiresAt);
    }

    public WebSocketTicketClaims parseWebSocketTicket(String ticket) {
        if (!StringUtils.hasText(ticket)) {
            throw new JwtException("WebSocket 票据不能为空");
        }
        Claims claims = parseClaims(ticket);
        if (!"WEBSOCKET".equals(claims.get("tokenUse", String.class))) {
            throw new JwtException("令牌用途不是 WebSocket 握手");
        }
        String purpose = claims.get("ticketPurpose", String.class);
        if (!StringUtils.hasText(claims.getId()) || !StringUtils.hasText(purpose)) {
            throw new JwtException("WebSocket 票据缺少必要声明");
        }
        return new WebSocketTicketClaims(
                claims.getId(),
                purpose,
                claims.getExpiration().toInstant());
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }

    public record IssuedWebSocketTicket(
            String token,
            String ticketId,
            String purpose,
            Instant expiresAt
    ) {
    }

    public record WebSocketTicketClaims(
            String ticketId,
            String purpose,
            Instant expiresAt
    ) {
    }
}
