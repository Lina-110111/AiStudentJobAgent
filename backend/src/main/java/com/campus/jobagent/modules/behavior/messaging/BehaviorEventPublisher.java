package com.campus.jobagent.modules.behavior.messaging;

import com.campus.jobagent.modules.behavior.service.BehaviorFeatureProcessor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.TimeUnit;

/**
 * 将已入库的行为事件投递到 Kafka，由特征计算消费者异步处理。
 * <p>
 * 当 Kafka 不可用或发送超时时，降级为当前实例直接调用
 * {@link BehaviorFeatureProcessor}；处理器以 event_id 幂等，
 * 因此即使 Kafka 迟到的投递与降级同时发生，特征权重也不会重复累加。
 * 本地降级使用独立的 REQUIRES_NEW 事务，避免在事务提交后回调中复用已完成的事务资源。
 */
@Component
public class BehaviorEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(BehaviorEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final BehaviorFeatureProcessor processor;
    private final TransactionTemplate fallbackTransaction;
    private final String topic;
    private final long sendTimeoutMs;

    public BehaviorEventPublisher(
            @Qualifier("behaviorKafkaTemplate") KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            BehaviorFeatureProcessor processor,
            PlatformTransactionManager transactionManager,
            @Value("${app.behavior.kafka.topic:jobagent.behavior-event}") String topic,
            @Value("${app.behavior.kafka.send-timeout-ms:3000}") long sendTimeoutMs) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.processor = processor;
        this.fallbackTransaction = new TransactionTemplate(transactionManager);
        this.fallbackTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.topic = topic;
        this.sendTimeoutMs = sendTimeoutMs;
    }

    public void publish(BehaviorEventMessage message) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException ex) {
            log.warn("行为事件序列化失败，改用本地特征计算: eventId={}", message.eventId());
            processLocally(message, "local-serialize-fallback");
            return;
        }

        try {
            kafkaTemplate.send(topic, String.valueOf(message.userId()), payload)
                    .orTimeout(sendTimeoutMs, TimeUnit.MILLISECONDS)
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.warn("行为事件投递 Kafka 失败/超时，降级本地计算: eventId={}, err={}",
                                    message.eventId(), rootMessage(error));
                            processLocally(message, "local-send-fallback");
                        }
                    });
        } catch (Exception ex) {
            log.warn("行为事件提交 Kafka 异常，降级本地计算: eventId={}, err={}",
                    message.eventId(), ex.getMessage());
            processLocally(message, "local-submit-fallback");
        }
    }

    private void processLocally(BehaviorEventMessage message, String consumerName) {
        fallbackTransaction.executeWithoutResult(status ->
                processor.process(message, consumerName));
    }

    private String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }
}
