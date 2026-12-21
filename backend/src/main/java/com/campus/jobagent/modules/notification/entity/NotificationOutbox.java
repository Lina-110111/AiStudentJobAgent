/*
 * 【实时通信与消息队列模块】Outbox 发件箱实体
 * 功能：对应 notification_outbox 表，保存待投递到 Kafka 的消息副本。
 * 逻辑：status + retry_count + next_retry_at + lease_until + publisher_id 共同支撑“多实例抢占、租约防重复发送、失败退避重试”。
 */
package com.campus.jobagent.modules.notification.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;
import com.campus.jobagent.modules.notification.enums.OutboxStatus;

import java.time.LocalDateTime;

@TableName("notification_outbox")
public class NotificationOutbox extends BaseEntity {

    private String eventId;
    private String topic;
    private String partitionKey;
    private String payload;
    private OutboxStatus status;
    private Integer retryCount;
    private LocalDateTime nextRetryAt;
    private LocalDateTime leaseUntil;
    private String publisherId;
    private String lastError;
    private LocalDateTime sentAt;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public String getPartitionKey() {
        return partitionKey;
    }

    public void setPartitionKey(String partitionKey) {
        this.partitionKey = partitionKey;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public void setStatus(OutboxStatus status) {
        this.status = status;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }

    public LocalDateTime getNextRetryAt() {
        return nextRetryAt;
    }

    public void setNextRetryAt(LocalDateTime nextRetryAt) {
        this.nextRetryAt = nextRetryAt;
    }

    public LocalDateTime getLeaseUntil() {
        return leaseUntil;
    }

    public void setLeaseUntil(LocalDateTime leaseUntil) {
        this.leaseUntil = leaseUntil;
    }

    public String getPublisherId() {
        return publisherId;
    }

    public void setPublisherId(String publisherId) {
        this.publisherId = publisherId;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }
}
