package com.campus.jobagent.modules.behavior.messaging;

import com.campus.jobagent.modules.behavior.service.BehaviorFeatureProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * 行为事件实时特征计算消费者。
 * 分区键为 userId，保证同一用户的事件按顺序处理；
 * 消费幂等由 behavior_consume_log(event_id) 保证。
 */
@Component
public class BehaviorEventKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(BehaviorEventKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final BehaviorFeatureProcessor processor;
    private final String consumerGroup;

    public BehaviorEventKafkaConsumer(
            ObjectMapper objectMapper,
            BehaviorFeatureProcessor processor,
            @Value("${app.behavior.kafka.consumer-group:behavior-feature-group}") String consumerGroup) {
        this.objectMapper = objectMapper;
        this.processor = processor;
        this.consumerGroup = consumerGroup;
    }

    @KafkaListener(
            topics = "${app.behavior.kafka.topic:jobagent.behavior-event}",
            groupId = "${app.behavior.kafka.consumer-group:behavior-feature-group}",
            autoStartup = "${app.behavior.kafka.listener-enabled:true}")
    public void onMessage(@Payload String payload,
                          @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String partitionKey,
                          Acknowledgment acknowledgment) throws Exception {
        BehaviorEventMessage message = objectMapper.readValue(payload, BehaviorEventMessage.class);
        boolean firstProcess = processor.process(message, consumerGroup);
        acknowledgment.acknowledge();
        if (firstProcess) {
            log.info("行为事件特征已计算: eventId={}, userId={}, key={}",
                    message.eventId(), message.userId(), partitionKey);
        }
    }
}
