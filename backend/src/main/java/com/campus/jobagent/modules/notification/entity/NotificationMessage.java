/*
 * 【实时通信与消息队列模块】通知消息实体
 * 功能：对应 notification_message 表，按用户维度持久化每一条通知。
 * 逻辑：delivered_at 为空表示尚未在 WebSocket 上确认收到（重连时用于补发），read_at 为空表示未读。
 */
package com.campus.jobagent.modules.notification.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

import java.time.LocalDateTime;

@TableName("notification_message")
public class NotificationMessage extends BaseEntity {

    private String eventId;
    private Long recipientId;
    private String notificationType;
    private String title;
    private String content;
    private String bizType;
    private String bizId;
    private LocalDateTime deliveredAt;
    private LocalDateTime readAt;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public Long getRecipientId() {
        return recipientId;
    }

    public void setRecipientId(Long recipientId) {
        this.recipientId = recipientId;
    }

    public String getNotificationType() {
        return notificationType;
    }

    public void setNotificationType(String notificationType) {
        this.notificationType = notificationType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public String getBizId() {
        return bizId;
    }

    public void setBizId(String bizId) {
        this.bizId = bizId;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }
}
