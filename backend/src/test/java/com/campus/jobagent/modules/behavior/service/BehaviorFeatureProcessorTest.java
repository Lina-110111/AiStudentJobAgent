package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.mapper.BehaviorEventMapper;
import com.campus.jobagent.modules.behavior.messaging.BehaviorEventMessage;
import com.campus.jobagent.modules.behavior.push.DashboardPushState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BehaviorFeatureProcessorTest {

    @Mock
    private BehaviorEventMapper mapper;

    @Mock
    private DashboardPushState pushState;

    @InjectMocks
    private BehaviorFeatureProcessor processor;

    @Test
    void shouldUpsertJobTypeAndCityFeaturesOnce() {
        when(mapper.insertConsumeLog("e1", "group-a")).thenReturn(1);
        BehaviorEventMapper.JobMetaRow meta = new BehaviorEventMapper.JobMetaRow();
        meta.setJobType("实习");
        meta.setCity("杭州");
        when(mapper.selectJobMeta(7L)).thenReturn(meta);

        boolean first = processor.process(message("e1", "VIEW_JOB", "7", null), "group-a");

        assertTrue(first);
        verify(mapper).upsertFeature(2L, "JOB_TYPE", "实习", 1.0);
        verify(mapper).upsertFeature(2L, "CITY", "杭州", 1.0);
        verify(pushState).markDirty();
    }

    @Test
    void shouldSkipDuplicateEventWithoutDoubleCounting() {
        when(mapper.insertConsumeLog("e2", "group-a")).thenReturn(0);

        boolean first = processor.process(message("e2", "APPLY_JOB", "9", null), "group-a");

        assertFalse(first);
        verify(mapper, never()).upsertFeature(
                org.mockito.ArgumentMatchers.anyLong(), anyString(), anyString(), anyDouble());
        verify(pushState, never()).markDirty();
    }

    @Test
    void shouldUpsertKeywordForSearchEvent() {
        when(mapper.insertConsumeLog(eq("e3"), anyString())).thenReturn(1);

        processor.process(message("e3", "SEARCH_JOB", null, "Vue"), "group-a");

        verify(mapper).upsertFeature(2L, "KEYWORD", "Vue", 3.0);
    }

    private BehaviorEventMessage message(String eventId, String type, String targetId, String keyword) {
        return new BehaviorEventMessage(
                eventId, 2L, type,
                targetId == null ? "SEARCH" : "JOB",
                targetId, keyword, null, null, "TEST");
    }
}
