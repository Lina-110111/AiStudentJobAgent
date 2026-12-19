package com.campus.jobagent.modules.notification.vo;

import java.time.LocalDateTime;

public record NotificationView(
        Long id,
        String eventId,
        String notificationType,
        String title,
        String content,
        String bizType,
        String bizId,
        LocalDateTime deliveredAt,
        LocalDateTime readAt,
        LocalDateTime createdAt
) {
}
