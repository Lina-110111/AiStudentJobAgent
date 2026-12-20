package com.campus.jobagent.modules.notification.websocket.ticket;

import com.campus.jobagent.modules.notification.websocket.WebSocketConnectionIdentity;
import org.springframework.util.StringUtils;

import java.util.Optional;

/** Redis 中保存的 WebSocket 票据服务端状态，不包含原始票据字符串。 */
public record WebSocketTicketRecord(
        String ticketIdHash,
        Long sessionId,
        Long userId,
        String jtiHash,
        WebSocketTicketPurpose purpose,
        long expiresAtEpochSecond
) {

    private static final String VERSION = "v1";

    public String encode() {
        return String.join("|",
                VERSION,
                ticketIdHash,
                String.valueOf(sessionId),
                String.valueOf(userId),
                jtiHash,
                purpose.name(),
                String.valueOf(expiresAtEpochSecond));
    }

    public static Optional<WebSocketTicketRecord> decode(String value) {
        if (!StringUtils.hasText(value)) {
            return Optional.empty();
        }
        String[] parts = value.split("\\|", -1);
        if (parts.length != 7 || !VERSION.equals(parts[0])) {
            return Optional.empty();
        }
        try {
            WebSocketTicketPurpose purpose = WebSocketTicketPurpose
                    .fromValue(parts[5])
                    .orElse(null);
            if (purpose == null) {
                return Optional.empty();
            }
            return Optional.of(new WebSocketTicketRecord(
                    parts[1],
                    Long.valueOf(parts[2]),
                    Long.valueOf(parts[3]),
                    parts[4],
                    purpose,
                    Long.parseLong(parts[6])));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    public WebSocketConnectionIdentity toConnectionIdentity() {
        return new WebSocketConnectionIdentity(userId, sessionId, jtiHash, purpose);
    }
}
