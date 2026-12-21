/*
 * 【实时通信与消息队列模块】Outbox 投递器单元测试
 * 功能：验证投递器的确认、重试与顺序保证。
 * 逻辑：包含：只有 Broker ack 之后才置 SENT、首条失败时按退避重试且不越过后续消息、重试次数耗尽后置 FAILED、租约抢占避免重复发送。
 */
package com.campus.jobagent.modules.notification.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.modules.notification.entity.NotificationOutbox;
import com.campus.jobagent.modules.notification.enums.OutboxStatus;
import com.campus.jobagent.modules.notification.mapper.NotificationOutboxMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationOutboxDispatcherTest {

    @Mock
    private NotificationOutboxMapper outboxMapper;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private NotificationOutboxDispatcher dispatcher;

    @BeforeAll
    static void initTable() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "outbox-test");
        TableInfoHelper.initTableInfo(assistant, NotificationOutbox.class);
    }

    @BeforeEach
    void setUp() {
        dispatcher = new NotificationOutboxDispatcher(outboxMapper, kafkaTemplate,
                "instance-a", 50, 3, 1, 60, 2, 300);
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsWithRecipientKeyAndMarksSentOnlyAfterBrokerAck() {
        NotificationOutbox item = item(1L, 0);
        SendResult<String, String> sendResult = mock(SendResult.class);
        RecordMetadata metadata = mock(RecordMetadata.class);
        when(sendResult.getRecordMetadata()).thenReturn(metadata);
        when(outboxMapper.selectDispatchable(any(), eq(50))).thenReturn(List.of(item));
        when(outboxMapper.claim(eq(1L), any(), any(), eq("instance-a"))).thenReturn(1);
        when(kafkaTemplate.send("jobagent.notification", "7", "payload"))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        assertEquals(1, dispatcher.dispatchPending());

        verify(kafkaTemplate).send("jobagent.notification", "7", "payload");
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<NotificationOutbox>> wrapper =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
        verify(outboxMapper).update(isNull(), wrapper.capture());
        var values = ((com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<NotificationOutbox>)
                wrapper.getValue()).getParamNameValuePairs();
        assertTrue(values.containsValue(OutboxStatus.SENT));
    }

    @Test
    @SuppressWarnings("unchecked")
    void failedFirstMessageRetriesWithBackoffAndDoesNotOvertakeSecondMessage() {
        NotificationOutbox first = item(1L, 0);
        NotificationOutbox second = item(2L, 0);
        when(outboxMapper.selectDispatchable(any(), eq(50))).thenReturn(List.of(first, second));
        when(outboxMapper.claim(eq(1L), any(), any(), eq("instance-a"))).thenReturn(1);
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker unavailable")));

        assertEquals(0, dispatcher.dispatchPending());

        verify(kafkaTemplate, never()).send(anyString(), eq("8"), anyString());
        verify(outboxMapper, never()).claim(eq(2L), any(), any(), anyString());
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<NotificationOutbox>> wrapper =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
        verify(outboxMapper).update(isNull(), wrapper.capture());
        var values = ((com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<NotificationOutbox>)
                wrapper.getValue()).getParamNameValuePairs();
        assertTrue(values.containsValue(OutboxStatus.PENDING));
        assertTrue(values.containsValue(1));
        assertTrue(values.values().stream().anyMatch(LocalDateTime.class::isInstance));
    }

    @Test
    @SuppressWarnings("unchecked")
    void exhaustedMessageMovesToFailedForManualGovernance() {
        NotificationOutbox item = item(1L, 2);
        NotificationOutbox second = item(2L, 0);
        second.setPartitionKey("8");
        when(outboxMapper.selectDispatchable(any(), eq(50))).thenReturn(List.of(item, second));
        when(outboxMapper.claim(eq(1L), any(), any(), eq("instance-a"))).thenReturn(1);
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("still unavailable")));

        dispatcher.dispatchPending();

        verify(outboxMapper, never()).claim(eq(2L), any(), any(), anyString());
        verify(kafkaTemplate, never()).send(anyString(), eq("8"), anyString());

        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<NotificationOutbox>> wrapper =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
        verify(outboxMapper).update(isNull(), wrapper.capture());
        var values = ((com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<NotificationOutbox>)
                wrapper.getValue()).getParamNameValuePairs();
        assertTrue(values.containsValue(OutboxStatus.FAILED));
        assertTrue(values.containsValue(3));
        assertTrue(values.containsValue(null));
    }

    @Test
    void skipsMessageClaimedByAnotherInstance() {
        NotificationOutbox item = item(1L, 0);
        when(outboxMapper.selectDispatchable(any(), eq(50))).thenReturn(List.of(item));
        when(outboxMapper.claim(eq(1L), any(), any(), eq("instance-a"))).thenReturn(0);

        assertEquals(0, dispatcher.dispatchPending());
        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
    }

    private static NotificationOutbox item(Long id, int retryCount) {
        NotificationOutbox item = new NotificationOutbox();
        item.setId(id);
        item.setEventId("event-" + id);
        item.setTopic("jobagent.notification");
        item.setPartitionKey("7");
        item.setPayload("payload");
        item.setStatus(OutboxStatus.PENDING);
        item.setRetryCount(retryCount);
        item.setNextRetryAt(LocalDateTime.now());
        return item;
    }
}
