package com.campus.jobagent.modules.behavior.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 实时数据大屏一次快照。所有指标均来自数据范围内的真实行为事件，
 * 无数据时返回 0 与空数组，不回退全校演示统计。
 */
public record RealtimeSnapshotView(
        String scopeType,
        String scopeDescription,
        LocalDateTime generatedAt,
        long todayEvents,
        long eventsLast30Minutes,
        long activeUsersToday,
        long activeUsersLast30Minutes,
        boolean demoData,
        String dataMode,
        String notice,
        List<TrendPoint> minuteTrend,
        List<NameValue> eventTypeDistribution,
        Funnel funnel,
        List<HotJob> hotJobs,
        List<NameValue> hotKeywords,
        RecommendationStats recommendation
) {

    public record TrendPoint(String time, long count) {
    }

    public record NameValue(String name, long value) {
    }

    public record Funnel(long viewJob, long clickJob, long searchJob, long applyJob) {
    }

    public record HotJob(
            String jobId,
            String jobName,
            String companyName,
            long eventCount,
            long userCount
    ) {
    }

    public record RecommendationStats(
            long impressions,
            long clicks,
            long applies,
            double clickThroughRate
    ) {
    }
}
