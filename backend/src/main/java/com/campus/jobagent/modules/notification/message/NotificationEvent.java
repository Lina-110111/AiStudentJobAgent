/*
 * 【实时通信与消息队列模块】Kafka 通知消息体
 * 功能：定义通知事件的字段：eventId、recipientId、类型、标题、内容、业务类型与业务 ID、创建时间。
 * 逻辑：生产端序列化后写入 Outbox 的 payload，消费端反序列化后直接构造 WebSocket 推送内容，生产与消费共用同一结构。
 */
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
