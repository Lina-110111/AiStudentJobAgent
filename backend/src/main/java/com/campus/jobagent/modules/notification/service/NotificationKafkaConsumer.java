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
