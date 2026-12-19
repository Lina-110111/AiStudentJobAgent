package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.behavior.mapper.RealtimeStatsMapper;
import com.campus.jobagent.modules.behavior.vo.RealtimeSnapshotView;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RealtimeScreenServiceImplTest {

    @Mock
    private RealtimeStatsMapper statsMapper;

    @Mock
    private DataScopeService dataScopeService;

    private RealtimeScreenServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RealtimeScreenServiceImpl(statsMapper, dataScopeService);
    }

    @Test
    void counselorSnapshotShouldBeScopedAndPaddedTo30Points() {
        when(dataScopeService.resolve(3L)).thenReturn(new DataScopeSnapshot(
                3L, Set.of("COUNSELOR"), Set.of(2L, 3L),
                Set.of(1L), Set.of(), Set.of()));

        RealtimeStatsMapper.SummaryRow summary = new RealtimeStatsMapper.SummaryRow();
        summary.setTodayEvents(120L);
        summary.setEvents30m(8L);
        summary.setActiveUsersToday(2L);
        summary.setActiveUsers30m(1L);
        summary.setDemoEventsToday(0L);
        when(statsMapper.selectSummary(anyList(), any(), any())).thenReturn(summary);
        when(statsMapper.selectMinuteTrend(anyList(), any())).thenReturn(List.of());
        when(statsMapper.selectTypeDistribution(anyList(), any())).thenReturn(List.of());

        RealtimeStatsMapper.FunnelRow funnel = new RealtimeStatsMapper.FunnelRow();
        funnel.setViewJob(10L);
        funnel.setClickJob(4L);
        funnel.setSearchJob(3L);
        funnel.setApplyJob(1L);
        when(statsMapper.selectFunnel(anyList(), any())).thenReturn(funnel);
        when(statsMapper.selectHotJobs(anyList(), any())).thenReturn(List.of());
        when(statsMapper.selectHotKeywords(anyList(), any())).thenReturn(List.of());
        when(statsMapper.countRecommendations(anyList(), any())).thenReturn(20L);

        RealtimeStatsMapper.RecommendationClickRow clicks =
                new RealtimeStatsMapper.RecommendationClickRow();
        clicks.setClicks(5L);
        clicks.setApplies(1L);
        when(statsMapper.selectRecommendationClicks(anyList(), any())).thenReturn(clicks);

        RealtimeSnapshotView view = service.snapshot(3L);

        assertEquals("COUNSELOR", view.scopeType());
        assertEquals("REAL", view.dataMode());
        assertEquals(120L, view.todayEvents());
        assertEquals(30, view.minuteTrend().size(), "缺失分钟应在服务端补 0");
        assertEquals(25.0, view.recommendation().clickThroughRate());
    }

    @Test
    void studentShouldBeForbiddenEvenIfPermissionMisconfigured() {
        when(dataScopeService.resolve(2L)).thenReturn(new DataScopeSnapshot(
                2L, Set.of("STUDENT"), Set.of(2L),
                Set.of(), Set.of(), Set.of()));

        assertThrows(BizException.class, () -> service.snapshot(2L));
    }

    @Test
    void emptyDataShouldKeepZeroAndNoticeWithoutDemoFallback() {
        when(dataScopeService.resolve(1L)).thenReturn(new DataScopeSnapshot(
                1L, Set.of("COLLEGE_ADMIN"), Set.of(1L, 2L),
                Set.of(), Set.of(1L), Set.of()));

        RealtimeStatsMapper.SummaryRow summary = new RealtimeStatsMapper.SummaryRow();
        when(statsMapper.selectSummary(anyList(), any(), any())).thenReturn(summary);
        when(statsMapper.selectMinuteTrend(anyList(), any())).thenReturn(List.of());
        when(statsMapper.selectTypeDistribution(anyList(), any())).thenReturn(List.of());
        when(statsMapper.selectFunnel(anyList(), any())).thenReturn(new RealtimeStatsMapper.FunnelRow());
        when(statsMapper.selectHotJobs(anyList(), any())).thenReturn(List.of());
        when(statsMapper.selectHotKeywords(anyList(), any())).thenReturn(List.of());
        when(statsMapper.countRecommendations(anyList(), any())).thenReturn(0L);
        when(statsMapper.selectRecommendationClicks(anyList(), any()))
                .thenReturn(new RealtimeStatsMapper.RecommendationClickRow());

        RealtimeSnapshotView view = service.snapshot(1L);

        assertEquals("COLLEGE_ADMIN", view.scopeType());
        assertTrue(view.todayEvents() == 0);
        assertTrue(view.notice() != null && view.notice().contains("暂无行为事件"));
    }
}
