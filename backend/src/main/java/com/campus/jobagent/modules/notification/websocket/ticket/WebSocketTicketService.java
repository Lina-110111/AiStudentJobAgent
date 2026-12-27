package com.campus.jobagent.modules.notification.websocket.ticket;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.notification.vo.WebSocketTicketView;
import com.campus.jobagent.security.AuthenticatedLoginSession;
import com.campus.jobagent.security.JwtTokenProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;

/**
 * WebSocket 短期票据的签发与一次性消费。
 *
 * <p>为什么需要 Ticket：WebSocket 握手只能带 URL 参数和有限的请求头，
 * 如果把长期有效的登录 JWT 放进 URL，会被记录到 nginx 日志和浏览器历史中。
 * 因此改为「先调接口领一张 60 秒有效的一次性 Ticket，再用它握手」。</p>
 *
 * <p>Ticket 在 Redis 中绑定了 sessionId、userId、jtiHash 和用途，
 * 握手时还要重新校验 TokenSession，Ticket 本身不是登录凭证。</p>
 */
@Service
public class WebSocketTicketService {

    private static final int RANDOM_ID_BYTES = 32;
    private static final int MAX_STORAGE_ATTEMPTS = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final JwtTokenProvider tokenProvider;
    private final HmacSha256Service hmacSha256Service;
    private final WebSocketTicketStore ticketStore;

    public WebSocketTicketService(
            JwtTokenProvider tokenProvider,
            HmacSha256Service hmacSha256Service,
            WebSocketTicketStore ticketStore) {
        this.tokenProvider = tokenProvider;
        this.hmacSha256Service = hmacSha256Service;
        this.ticketStore = ticketStore;
    }

    /**
     * 为当前登录用户签发一张 WebSocket Ticket。
     *
     * <p>流程：确认登录会话 → 校验该用途是否允许 → 生成 32 字节随机 ID → 签发 JWT 票据 →
     * 以「不存在才写入」（SET NX）保存绑定关系，ID 冲突最多重试 3 次。</p>
     *
     * @param authentication 当前认证信息，必须带有服务端会话
     * @param purpose        票据用途，用于隔离不同 WebSocket 场景
     * @return 票据字符串、有效期（60 秒）和握手地址
     * @throws AccessDeniedException 未登录或该用户不允许使用此用途时抛出
     * @throws BizException          多次生成冲突时抛出
     */
    public WebSocketTicketView issue(
            Authentication authentication,
            WebSocketTicketPurpose purpose) {
        AuthenticatedLoginSession session = authenticatedSession(authentication);
        if (!purpose.isPermitted(session)) {
            throw new AccessDeniedException("当前用户没有签发该 WebSocket 票据的权限");
        }

        for (int attempt = 0; attempt < MAX_STORAGE_ATTEMPTS; attempt++) {
            String ticketId = randomTicketId();
            JwtTokenProvider.IssuedWebSocketTicket issued =
                    tokenProvider.generateWebSocketTicket(ticketId, purpose.name());
            String ticketIdHash = hmacSha256Service.hash(ticketId);
            Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
            Duration ttl = Duration.between(now, issued.expiresAt());
            if (ttl.isZero() || ttl.isNegative()) {
                throw new IllegalStateException("WebSocket 票据签发时间异常");
            }
            WebSocketTicketRecord record = new WebSocketTicketRecord(
                    ticketIdHash,
                    session.sessionId(),
                    session.userId(),
                    session.jtiHash(),
                    purpose,
                    issued.expiresAt().getEpochSecond());
            if (ticketStore.save(ticketIdHash, record, ttl)) {
                return new WebSocketTicketView(issued.token(), 60, "/ws/notifications");
            }
        }
        throw new BizException(ResultCode.SYSTEM_ERROR, "WebSocket 票据生成冲突，请稍后重试");
    }

    /**
     * 验证签名与声明后立即原子消费 Redis 记录。
     *
     * <p>后续任何校验失败都不会恢复已经消费的票据。</p>
     *
     * @param rawTicket 握手 URL 中携带的票据
     * @return 票据绑定的会话信息，供握手拦截器建立连接身份
     * @throws IllegalArgumentException 票据为空、已使用、过期或绑定关系不一致时抛出
     */
    public WebSocketTicketRecord consume(String rawTicket) {
        if (!StringUtils.hasText(rawTicket)) {
            throw invalidTicket();
        }
        JwtTokenProvider.WebSocketTicketClaims claims =
                tokenProvider.parseWebSocketTicket(rawTicket);
        WebSocketTicketPurpose purpose = WebSocketTicketPurpose.fromValue(claims.purpose())
                .orElseThrow(this::invalidTicket);
        String ticketIdHash = hmacSha256Service.hash(claims.ticketId());

        Optional<WebSocketTicketRecord> consumed = ticketStore.consume(ticketIdHash);
        WebSocketTicketRecord record = consumed.orElseThrow(this::invalidTicket);
        Instant now = Instant.now();
        if (!ticketIdHash.equals(record.ticketIdHash())
                || record.purpose() != purpose
                || record.expiresAtEpochSecond() != claims.expiresAt().getEpochSecond()
                || !now.isBefore(claims.expiresAt())) {
            throw invalidTicket();
        }
        return record;
    }

    /**
     * 取出服务端登录会话；没有有效会话时不允许签发票据。
     *
     * @param authentication 当前认证信息
     * @return 服务端会话
     * @throws AccessDeniedException 未认证或缺少会话时抛出
     */
    private AuthenticatedLoginSession authenticatedSession(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getDetails() instanceof AuthenticatedLoginSession session)) {
            throw new AccessDeniedException("当前请求没有经过验证的登录会话");
        }
        return session;
    }

    /** 使用 SecureRandom 生成 32 字节随机 ID，再做 URL 安全的 Base64 编码，保证不可猜测 */
    private String randomTicketId() {
        byte[] bytes = new byte[RANDOM_ID_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** 票据不可用时的统一异常，不区分具体原因，避免被探测 */
    private IllegalArgumentException invalidTicket() {
        return new IllegalArgumentException("WebSocket 票据无效或已使用");
    }
}
