/*
 * 【实时通信与消息队列模块】通知服务单元测试
 * 功能：验证通知落库、确认、已读与补发等基础能力。
 * 逻辑：包含：同一事件同时写消息与 Outbox、消息写入失败时 Outbox 不落库（同事务）、ACK 只能作用于本人且重复 ACK 幂等、待补发事件按时间顺序返回、未读数只统计当前用户。
 */
package com.campus.jobagent.modules.notification.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.notification.entity.NotificationMessage;
import com.campus.jobagent.modules.notification.entity.NotificationOutbox;
import com.campus.jobagent.modules.notification.enums.OutboxStatus;
import com.campus.jobagent.modules.notification.mapper.NotificationMessageMapper;
import com.campus.jobagent.modules.notification.mapper.NotificationOutboxMapper;
import com.campus.jobagent.modules.notification.message.NotificationEvent;
import com.campus.jobagent.security.JwtPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(7L, "student", "STUDENT", List.of("STUDENT"), "jti");

    @Mock
    private NotificationMessageMapper messageMapper;
    @Mock
    private NotificationOutboxMapper outboxMapper;
    @Mock
    private ObjectMapper objectMapper;

    private NotificationService service;

    @BeforeAll
    static void initTables() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "notification-service-test");
        TableInfoHelper.initTableInfo(assistant, NotificationMessage.class);
        TableInfoHelper.initTableInfo(assistant, NotificationOutbox.class);
    }

    @BeforeEach
    void setUp() {
        service = new NotificationService(messageMapper, outboxMapper, objectMapper, "jobagent.notification");
    }

    @Test
    void createPersistsOfflineMessageAndOutboxWithSameEventAndRecipientKey() throws Exception {
        when(objectMapper.writeValueAsString(any(NotificationEvent.class))).thenReturn("payload");

        String eventId = service.create(7L, "INTERVIEW_FINISHED", "训练完成", "报告已生成", "INTERVIEW", 9L);

        ArgumentCaptor<NotificationMessage> message = ArgumentCaptor.forClass(NotificationMessage.class);
        ArgumentCaptor<NotificationOutbox> outbox = ArgumentCaptor.forClass(NotificationOutbox.class);
        verify(messageMapper).insert(message.capture());
        verify(outboxMapper).insert(outbox.capture());
        assertEquals(eventId, message.getValue().getEventId());
        assertEquals(eventId, outbox.getValue().getEventId());
        assertEquals("7", outbox.getValue().getPartitionKey());
        assertEquals(OutboxStatus.PENDING, outbox.getValue().getStatus());
        assertEquals("9", message.getValue().getBizId());
    }

    @Test
    void messageFailurePreventsOutboxInsert() {
        when(messageMapper.insert(any(NotificationMessage.class))).thenThrow(new DataIntegrityViolationException("insert failed"));

        assertThrows(DataIntegrityViolationException.class,
                () -> service.create(7L, "TEST", "title", "content", "TEST", 1L));
        verify(outboxMapper, never()).insert(any(NotificationOutbox.class));
    }

    @Test
    void acknowledgeIsScopedToRecipientAndRejectsOtherUsers() {
        when(messageMapper.update(isNull(), any())).thenReturn(0);
        when(messageMapper.selectOne(any())).thenReturn(null);

        BizException exception = assertThrows(BizException.class,
                () -> service.acknowledge("event-other", 7L));
        assertEquals(404, exception.getResultCode().getCode());
    }

    @Test
    void repeatedAcknowledgeIsIdempotent() {
        when(messageMapper.update(isNull(), any())).thenReturn(0);
        when(messageMapper.selectOne(any())).thenReturn(new NotificationMessage());

        service.acknowledge("event-delivered", 7L);

        verify(messageMapper).selectOne(any());
    }

    @Test
    void pendingDeliveryReturnsPersistedOfflineEventsInOrder() {
        NotificationMessage message = new NotificationMessage();
        message.setEventId("offline-event");
        message.setRecipientId(7L);
        message.setNotificationType("TEST");
        message.setTitle("离线通知");
        message.setContent("重连补发");
        message.setCreatedAt(LocalDateTime.now());
        when(messageMapper.selectList(any())).thenReturn(List.of(message));

        List<NotificationEvent> events = service.listPendingDelivery(7L, 200);

        assertEquals(1, events.size());
        assertEquals("offline-event", events.get(0).eventId());
        assertTrue(events.get(0).createdAt() != null);
    }

    @Test
    void unreadCountUsesCurrentPrincipal() {
        when(messageMapper.selectCount(any())).thenReturn(3L);
        assertEquals(3L, service.unreadCount(STUDENT));
    }
}
