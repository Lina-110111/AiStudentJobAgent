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

/**
 * JWT 的签发与解析，使用 HS256 对称签名。
 *
 * <p>本类同时处理两种令牌，但用途严格隔离：</p>
 * <ul>
 *   <li>登录访问令牌：带 userId、角色、jti，用于普通 API 鉴权；</li>
 *   <li>WebSocket 一次性 Ticket：带 tokenUse=WEBSOCKET，60 秒有效，只能用于握手。</li>
 * </ul>
 *
 * <p>签名密钥来自环境变量 JWT_SECRET，未配置时不允许签发任何令牌。</p>
 */
@Component
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long expireMinutes;
    private final String issuer;

    /**
     * 构造令牌提供器并校验密钥强度。
     *
     * @param secret        HS256 密钥，至少 32 字节，否则直接启动失败
     * @param expireMinutes 登录令牌有效期，默认 720 分钟（12 小时）
     * @param issuer        签发方标识，解析时会强制校验，防止跨系统令牌混用
     */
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

    /** @return 是否已配置签名密钥；未配置时所有令牌校验都会失败 */
    public boolean isConfigured() {
        return secretKey != null;
    }

    /**
     * 签发不带 jti 的访问令牌（兼容旧流程）。
     *
     * @param userId      用户 ID
     * @param username    用户名，写入 subject
     * @param roleCode    主角色编码
     * @param permissions 权限码列表，写入声明（实际鉴权仍以数据库为准）
     * @return 签名后的 JWT 字符串
     */
    public String generateToken(Long userId, String username, String roleCode,
                                List<String> permissions) {
        List<String> roleCodes = StringUtils.hasText(roleCode)
                ? List.of(roleCode)
                : List.of();
        return buildToken(userId, username, roleCode, roleCodes, permissions, null);
    }

    /**
     * 签发带 jti 的访问令牌，jti 与服务端 TokenSession 一一对应，是主动撤销登录的依据。
     *
     * @param userId    用户 ID，必须为正数
     * @param username  用户名，不能为空
     * @param roleCodes 角色编码列表，至少一个，方法内会去重并过滤空值
     * @param jti       令牌唯一标识，长度不超过 128
     * @return 签名后的 JWT 字符串
     * @throws IllegalArgumentException 参数不合法时抛出
     */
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

    /**
     * 组装并签名 JWT，是所有签发方法的唯一出口。
     *
     * @param jti 令牌唯一标识；为空则不写入 jti 声明
     * @return 紧凑格式的 JWT
     * @throws IllegalStateException 未配置密钥时抛出
     */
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

    /**
     * 校验是否为合法的「登录访问令牌」。
     *
     * <p>除了签名和有效期，还要求令牌不含 tokenUse 声明：
     * 这样 WebSocket Ticket 即使签名正确，也不能被当成 API 访问令牌使用。</p>
     *
     * @param token 待校验令牌
     * @return true 表示可以作为 API 访问令牌继续走会话校验
     */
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

    /**
     * 解析并验证 JWT，签名错误、过期、签发方不符都会抛出异常。
     *
     * @param token JWT 字符串
     * @return 令牌中的声明
     * @throws JwtException 令牌非法或已过期
     */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 把 JWT 声明转换成系统内部使用的用户主体。
     *
     * @param claims 已验证的声明
     * @return 包含用户 ID、用户名、角色和 jti 的主体对象
     */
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

    /**
     * 读取令牌中声明的权限码。
     *
     * @param claims 已验证的声明
     * @return 权限码列表，没有声明时返回空列表
     */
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
     *
     * @param ticketId 票据 ID，与 Redis 中的记录对应
     * @param purpose  票据用途，握手时会再次核对
     * @return 票据内容及其过期时间（签发后 60 秒）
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

    /**
     * 解析 WebSocket 票据并校验用途，防止与登录令牌混用。
     *
     * @param ticket 握手时携带的票据
     * @return 票据 ID、用途和过期时间
     * @throws JwtException 票据为空、用途不符或缺少必要声明时抛出
     */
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

    /** @return 配置的登录令牌有效期（分钟） */
    public long getExpireMinutes() {
        return expireMinutes;
    }

    /** 已签发的 WebSocket 票据及其元信息 */
    public record IssuedWebSocketTicket(
            String token,
            String ticketId,
            String purpose,
            Instant expiresAt
    ) {
    }

    /** 从 WebSocket 票据中解析出的关键声明 */
    public record WebSocketTicketClaims(
            String ticketId,
            String purpose,
            Instant expiresAt
    ) {
    }
}
