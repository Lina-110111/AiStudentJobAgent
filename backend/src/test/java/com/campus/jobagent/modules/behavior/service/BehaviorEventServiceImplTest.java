package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.behavior.dto.BehaviorEventBatchRequest;
import com.campus.jobagent.modules.behavior.dto.BehaviorEventRequest;
import com.campus.jobagent.modules.behavior.mapper.BehaviorEventMapper;
import com.campus.jobagent.modules.behavior.messaging.BehaviorEventMessage;
import com.campus.jobagent.modules.behavior.messaging.BehaviorEventPublisher;
import com.campus.jobagent.modules.behavior.vo.BehaviorEventAcceptView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BehaviorEventServiceImplTest {

    @Mock
    private BehaviorEventMapper eventMapper;

    @Mock
    private BehaviorEventPublisher eventPublisher;

    private BehaviorEventServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BehaviorEventServiceImpl(eventMapper, eventPublisher);
    }

    @Test
    void shouldPersistAndPublishNewEventWhenNoTransactionActive() {
        BehaviorEventRequest item = new BehaviorEventRequest();
        item.setEventType("VIEW_JOB");
        item.setTargetType("JOB");
        item.setTargetId("7");

        when(eventMapper.insertIgnore(anyString(), eq(2L), eq("VIEW_JOB"),
                eq("JOB"), eq("7"), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);

        BehaviorEventAcceptView result = service.recordEvents(2L, batch(item));

        assertEquals(1, result.accepted());
        assertEquals(0, result.duplicated());
        verify(eventPublisher).publish(any(BehaviorEventMessage.class));
    }

    @Test
    void shouldPublishOnlyAfterTransactionCommit() {
        BehaviorEventRequest item = new BehaviorEventRequest();
        item.setEventId("tx-commit");
        item.setEventType("VIEW_JOB");
        item.setTargetType("JOB");
        item.setTargetId("7");

        when(eventMapper.insertIgnore(anyString(), eq(2L), eq("VIEW_JOB"),
                eq("JOB"), eq("7"), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            BehaviorEventAcceptView result = service.recordEvents(2L, batch(item));

            assertEquals(1, result.accepted());
            verify(eventPublisher, never()).publish(any());
            assertFalse(TransactionSynchronizationManager.getSynchronizations().isEmpty());

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);

            verify(eventPublisher).publish(any(BehaviorEventMessage.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void shouldNotPublishWhenTransactionRollsBack() {
        BehaviorEventRequest item = new BehaviorEventRequest();
        item.setEventId("tx-rollback");
        item.setEventType("VIEW_JOB");
        item.setTargetType("JOB");
        item.setTargetId("7");

        when(eventMapper.insertIgnore(anyString(), eq(2L), eq("VIEW_JOB"),
                eq("JOB"), eq("7"), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            service.recordEvents(2L, batch(item));
            verify(eventPublisher, never()).publish(any());

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(
                            TransactionSynchronization.STATUS_ROLLED_BACK));

            verify(eventPublisher, never()).publish(any());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void shouldNotPublishAnyEventWhenLaterItemInvalidatesBatch() {
        BehaviorEventRequest valid = new BehaviorEventRequest();
        valid.setEventId("tx-batch-valid");
        valid.setEventType("VIEW_JOB");
        valid.setTargetType("JOB");
        valid.setTargetId("7");

        BehaviorEventRequest invalid = new BehaviorEventRequest();
        invalid.setEventType("DROP_TABLE");

        when(eventMapper.insertIgnore(anyString(), eq(2L), eq("VIEW_JOB"),
                eq("JOB"), eq("7"), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThrows(BizException.class,
                    () -> service.recordEvents(2L, batch(valid, invalid)));

            verify(eventPublisher, never()).publish(any());
            assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void shouldPublishAllAcceptedMessagesInOrderAfterCommit() {
        BehaviorEventRequest first = new BehaviorEventRequest();
        first.setEventId("tx-order-1");
        first.setEventType("VIEW_JOB");
        first.setTargetType("JOB");
        first.setTargetId("7");

        BehaviorEventRequest second = new BehaviorEventRequest();
        second.setEventId("tx-order-2");
        second.setEventType("SEARCH_JOB");
        second.setKeyword("Java");

        when(eventMapper.insertIgnore(anyString(), eq(2L), anyString(),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            BehaviorEventAcceptView result = service.recordEvents(2L, batch(first, second));

            assertEquals(2, result.accepted());
            verify(eventPublisher, never()).publish(any());

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);

            ArgumentCaptor<BehaviorEventMessage> captor =
                    ArgumentCaptor.forClass(BehaviorEventMessage.class);
            verify(eventPublisher, times(2)).publish(captor.capture());
            assertEquals(List.of("tx-order-1", "tx-order-2"),
                    captor.getAllValues().stream()
                            .map(BehaviorEventMessage::eventId)
                            .toList());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void shouldCountDuplicatesAndSkipPublish() {
        BehaviorEventRequest item = new BehaviorEventRequest();
        item.setEventType("CLICK_JOB");
        item.setTargetId("7");
        item.setEventId("fixed-event-id");

        when(eventMapper.insertIgnore(anyString(), eq(2L), anyString(),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        BehaviorEventAcceptView result = service.recordEvents(2L, batch(item));

        assertEquals(0, result.accepted());
        assertEquals(1, result.duplicated());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void shouldRejectUnknownEventType() {
        BehaviorEventRequest item = new BehaviorEventRequest();
        item.setEventType("DROP_TABLE");

        assertThrows(BizException.class, () -> service.recordEvents(2L, batch(item)));
        verify(eventMapper, never()).insertIgnore(
                anyString(), any(), anyString(), any(), any(), any(),
                any(), any(), any(), any(), any());
    }

    @Test
    void systemEventShouldSwallowPersistenceFailure() {
        when(eventMapper.insertIgnore(anyString(), any(), anyString(),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new RuntimeException("db down"));

        // 不抛异常即通过：服务端采集是旁路能力。
        service.recordSystemEvent(99L, "VIEW_JOB", "JOB", "1", "SERVER_ASPECT");
    }

    private BehaviorEventBatchRequest batch(BehaviorEventRequest... items) {
        BehaviorEventBatchRequest request = new BehaviorEventBatchRequest();
        request.setEvents(List.of(items));
        return request;
    }
}
