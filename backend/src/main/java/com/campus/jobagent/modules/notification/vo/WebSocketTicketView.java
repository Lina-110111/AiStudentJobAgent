package com.campus.jobagent.modules.notification.vo;

public record WebSocketTicketView(
        String ticket,
        long expiresIn,
        String path
) {
}
