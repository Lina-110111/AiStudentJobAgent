/*
 * 【实时通信与消息队列模块】通知列表视图
 * 功能：前端通知中心列表的返回结构：事件 ID、类型、标题、内容、业务关联、送达与已读时间。
 * 逻辑：由 NotificationMessage 实体转换而来，前端用它渲染列表并判断是否未读。
 */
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
