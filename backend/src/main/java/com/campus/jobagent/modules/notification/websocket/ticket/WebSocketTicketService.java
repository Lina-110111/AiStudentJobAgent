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

/** WebSocket 短期票据的签发与一次性消费。 */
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

    private AuthenticatedLoginSession authenticatedSession(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getDetails() instanceof AuthenticatedLoginSession session)) {
            throw new AccessDeniedException("当前请求没有经过验证的登录会话");
        }
        return session;
    }

    private String randomTicketId() {
        byte[] bytes = new byte[RANDOM_ID_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private IllegalArgumentException invalidTicket() {
        return new IllegalArgumentException("WebSocket 票据无效或已使用");
    }
}
