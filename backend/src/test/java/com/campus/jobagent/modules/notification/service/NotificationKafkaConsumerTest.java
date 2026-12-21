/*
 * 【实时通信与消息队列模块】Kafka 消费端单元测试
 * 功能：验证消费端的消息校验、幂等与位点提交行为。
 * 逻辑：包含：eventId/recipientId 缺失或分区键不一致时抛错、重复事件命中消费日志唯一键时直接 ACK 不重复推送、用户离线时仍确认位点。
 */
package com.campus.jobagent.modules.notification.service;

import com.campus.jobagent.modules.notification.entity.NotificationConsumeLog;
import com.campus.jobagent.modules.notification.mapper.NotificationConsumeLogMapper;
import com.campus.jobagent.modules.notification.message.NotificationEvent;
import com.campus.jobagent.modules.notification.websocket.NotificationWebSocketRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.kafka.support.Acknowledgment;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationKafkaConsumerTest {

    @Mock
    private NotificationConsumeLogMapper consumeLogMapper;
    @Mock
    private NotificationWebSocketRegistry registry;
    @Mock
    private Acknowledgment acknowledgment;

    private ObjectMapper objectMapper;
    private NotificationKafkaConsumer consumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        consumer = new NotificationKafkaConsumer(consumeLogMapper, registry, objectMapper,
                "notification-broadcast-instance-a");
    }

    @Test
    void insertsDedupLogPushesAndManuallyAcknowledges() throws Exception {
        when(registry.sendToUser(eq(7L), anyString())).thenReturn(1);

        consumer.onMessage(payload(), "7", acknowledgment);

        verify(consumeLogMapper).insert(any(NotificationConsumeLog.class));
        verify(registry).sendToUser(eq(7L), anyString());
        verify(acknowledgment).acknowledge();
    }

    @Test
    void duplicateEventAcknowledgesWithoutSecondPush() throws Exception {
        when(consumeLogMapper.insert(any(NotificationConsumeLog.class))).thenThrow(new DuplicateKeyException("duplicate"));

        consumer.onMessage(payload(), "7", acknowledgment);

        verify(registry, never()).sendToUser(any(), anyString());
        verify(acknowledgment).acknowledge();
    }

    @Test
    void offlineRecipientStillAcknowledgesBecauseMessageIsPersistent() throws Exception {
        when(registry.sendToUser(eq(7L), anyString())).thenReturn(0);

        consumer.onMessage(payload(), "7", acknowledgment);

        verify(acknowledgment).acknowledge();
    }

    @Test
    void wrongPartitionKeyIsRejectedWithoutAcknowledgment() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> consumer.onMessage(payload(), "8", acknowledgment));
        verify(consumeLogMapper, never()).insert(any(NotificationConsumeLog.class));
        verify(acknowledgment, never()).acknowledge();
    }

    private String payload() throws Exception {
        return objectMapper.writeValueAsString(new NotificationEvent("event-1", 7L,
                "TEST", "title", "content", "INTERVIEW", "9", LocalDateTime.now()));
    }
}
