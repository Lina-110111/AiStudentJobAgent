package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketPurpose;

/** 建立 WebSocket 时由服务端保存的不可变会话身份。 */
public record WebSocketConnectionIdentity(
        Long userId,
        Long sessionId,
        String jtiHash,
        WebSocketTicketPurpose purpose
) {
}
