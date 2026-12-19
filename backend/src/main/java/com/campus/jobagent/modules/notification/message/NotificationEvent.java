package com.campus.jobagent.modules.notification.message;

import java.time.LocalDateTime;

public record NotificationEvent(
        String eventId,
        Long recipientId,
        String notificationType,
        String title,
        String content,
        String bizType,
        String bizId,
        LocalDateTime createdAt
) {
}
