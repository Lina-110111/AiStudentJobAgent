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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
    void shouldPersistAndPublishNewEvent() {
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

    private BehaviorEventBatchRequest batch(BehaviorEventRequest item) {
        BehaviorEventBatchRequest request = new BehaviorEventBatchRequest();
        request.setEvents(List.of(item));
        return request;
    }
}
