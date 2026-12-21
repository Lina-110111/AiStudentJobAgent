/*
 * 【实时通信与消息队列模块】Kafka 通知消费端
 * 功能：消费通知主题，把消息实时推送给本实例上的在线用户。
 * 逻辑：先校验 eventId/recipientId 并要求分区键等于 recipientId（顺序约束）→ 写消费幂等日志（唯一键冲突即重复消息，直接 ACK 返回）→ 通过连接注册表推送 → 手动提交位点；用户离线也确认，因为消息已落库、重连会补发未确认通知。
 */
package com.campus.jobagent.modules.notification.service;

import com.campus.jobagent.modules.notification.entity.NotificationConsumeLog;
import com.campus.jobagent.modules.notification.mapper.NotificationConsumeLogMapper;
import com.campus.jobagent.modules.notification.message.NotificationEvent;
import com.campus.jobagent.modules.notification.websocket.NotificationWebSocketRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class NotificationKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationKafkaConsumer.class);

    private final NotificationConsumeLogMapper consumeLogMapper;
    private final NotificationWebSocketRegistry registry;
    private final ObjectMapper objectMapper;
    private final String consumerName;

    public NotificationKafkaConsumer(
            NotificationConsumeLogMapper consumeLogMapper,
            NotificationWebSocketRegistry registry,
            ObjectMapper objectMapper,
            @Value("${app.notification.kafka.consumer-group-prefix:notification-broadcast-}${app.instance-id:local}")
            String consumerName) {
        this.consumeLogMapper = consumeLogMapper;
        this.registry = registry;
        this.objectMapper = objectMapper;
        this.consumerName = consumerName;
    }

    @KafkaListener(
            topics = "${app.notification.kafka.topic:jobagent.notification}",
            groupId = "${app.notification.kafka.consumer-group-prefix:notification-broadcast-}${app.instance-id:local}",
            autoStartup = "${app.notification.kafka.listener-enabled:true}")
    public void onMessage(@Payload String payload,
                          @Header(KafkaHeaders.RECEIVED_KEY) String partitionKey,
                          Acknowledgment acknowledgment) throws Exception {
        NotificationEvent event = objectMapper.readValue(payload, NotificationEvent.class);
        if (event.eventId() == null || event.recipientId() == null
                || !String.valueOf(event.recipientId()).equals(partitionKey)) {
            throw new IllegalArgumentException("通知事件或分区键无效");
        }
        ObjectNode envelope = objectMapper.createObjectNode();
        envelope.put("type", "NOTIFICATION");
        envelope.set("data", objectMapper.valueToTree(event));
        String webSocketPayload = objectMapper.writeValueAsString(envelope);

        // 消费幂等：先插消费日志，唯一键 (consumer_name, event_id) 冲突说明是重复投递，直接确认后丢弃。
        NotificationConsumeLog consumeLog = new NotificationConsumeLog();
        consumeLog.setConsumerName(consumerName);
        consumeLog.setEventId(event.eventId());
        consumeLog.setConsumedAt(LocalDateTime.now());
        try {
            consumeLogMapper.insert(consumeLog);
        } catch (DuplicateKeyException ex) {
            acknowledgment.acknowledge();
            log.info("Duplicate notification ignored: consumer={}, eventId={}", consumerName, event.eventId());
            return;
        }

        int pushed = registry.sendToUser(event.recipientId(), webSocketPayload);
        // 手动提交消费位点；用户离线时仍确认，因为通知已在业务事务中持久化，重连会补发。
        acknowledgment.acknowledge();
        log.info("Notification consumed: consumer={}, eventId={}, localPushed={}",
                consumerName, event.eventId(), pushed);
    }
}
