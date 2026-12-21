/*
 * 【实时通信与消息队列模块】Kafka 消费幂等日志实体
 * 功能：对应 notification_consume_log 表，记录某个消费者已处理过哪个事件。
 * 逻辑：以 (consumer_name, event_id) 唯一键去重：插入成功代表首次消费，抛唯一键冲突即说明是重复投递。
 */
package com.campus.jobagent.modules.notification.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

import java.time.LocalDateTime;

@TableName("notification_consume_log")
public class NotificationConsumeLog extends BaseEntity {

    private String consumerName;
    private String eventId;
    private LocalDateTime consumedAt;

    public String getConsumerName() {
        return consumerName;
    }

    public void setConsumerName(String consumerName) {
        this.consumerName = consumerName;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public LocalDateTime getConsumedAt() {
        return consumedAt;
    }

    public void setConsumedAt(LocalDateTime consumedAt) {
        this.consumedAt = consumedAt;
    }
}
