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
import java.util.UUID;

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

    /** 仅用于 WebSocket 握手的短期票据，不能作为普通 API 访问令牌使用。 */
    public String generateWebSocketTicket(JwtPrincipal principal) {
        if (secretKey == null) {
            throw new IllegalStateException("JWT_SECRET 尚未配置，不能签发 WebSocket 票据");
        }
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject(principal.username())
                .claim("userId", principal.userId())
                .claim("roleCode", principal.roleCode())
                .claim("roles", principal.roleCodes())
                .claim("tokenUse", "WEBSOCKET")
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(60, ChronoUnit.SECONDS)))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    public JwtPrincipal parseWebSocketTicket(String ticket) {
        Claims claims = parseClaims(ticket);
        if (!"WEBSOCKET".equals(claims.get("tokenUse", String.class))) {
            throw new JwtException("令牌用途不是 WebSocket 握手");
        }
        return toPrincipal(claims);
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }
}
