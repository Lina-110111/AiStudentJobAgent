package com.campus.jobagent.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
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
        if (secretKey == null) {
            throw new IllegalStateException("JWT_SECRET 尚未配置，不能签发令牌");
        }
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject(username)
                .claim("userId", userId)
                .claim("roleCode", roleCode)
                .claim("permissions", permissions == null ? List.of() : permissions)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expireMinutes, ChronoUnit.MINUTES)))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    public boolean validate(String token) {
        if (secretKey == null || !StringUtils.hasText(token)) {
            return false;
        }
        try {
            parseClaims(token);
            return true;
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
        return new JwtPrincipal(
                userId == null ? null : userId.longValue(),
                claims.getSubject(),
                roleCode);
    }

    public List<String> getPermissions(Claims claims) {
        List<?> values = claims.get("permissions", List.class);
        if (values == null) {
            return List.of();
        }
        return values.stream().map(String::valueOf).toList();
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }
}
