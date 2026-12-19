package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.behavior.mapper.RealtimeStatsMapper;
import com.campus.jobagent.modules.behavior.vo.RealtimeSnapshotView;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RealtimeScreenServiceImpl implements RealtimeScreenService {

    private static final DateTimeFormatter MINUTE_LABEL = DateTimeFormatter.ofPattern("HH:mm");

    private final RealtimeStatsMapper statsMapper;
    private final DataScopeService dataScopeService;

    public RealtimeScreenServiceImpl(RealtimeStatsMapper statsMapper,
                                     DataScopeService dataScopeService) {
        this.statsMapper = statsMapper;
        this.dataScopeService = dataScopeService;
    }

    @Override
    @Transactional(readOnly = true)
    public RealtimeSnapshotView snapshot(Long userId) {
        DataScopeSnapshot scope = dataScopeService.resolve(userId);
        boolean collegeAdmin = scope.roleCodes().contains(RoleCode.COLLEGE_ADMIN.name());
        boolean counselor = scope.roleCodes().contains(RoleCode.COUNSELOR.name());

        if (!collegeAdmin && !counselor) {
            // 接口权限之外再做一次角色/数据范围兜底，避免误授权导致越权看大屏。
            throw new BizException(ResultCode.FORBIDDEN);
        }

        String scopeType = collegeAdmin ? "COLLEGE_ADMIN" : "COUNSELOR";
        String scopeDescription = collegeAdmin
                ? "数据范围：本院系授权范围内学生的实时行为"
                : "数据范围：本人所带班级学生的实时行为";

        List<Long> userIds = new ArrayList<>(scope.accessibleUserIds());
        if (userIds.isEmpty()) {
            // DataScopeService 至少包含本人；这里再兜底，避免 IN () 语法错误。
            userIds = List.of(userId);
        }

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        LocalDateTime halfHourAgo = now.minusMinutes(29);
        LocalDateTime dayAgo = now.minusHours(24);

        RealtimeStatsMapper.SummaryRow summary =
                statsMapper.selectSummary(userIds, dayStart, halfHourAgo);

        List<RealtimeSnapshotView.TrendPoint> trend = buildMinuteTrend(userIds, halfHourAgo);

        List<RealtimeSnapshotView.NameValue> typeDistribution =
                statsMapper.selectTypeDistribution(userIds, dayStart).stream()
                        .map(row -> new RealtimeSnapshotView.NameValue(
                                row.getName(), nz(row.getValue())))
                        .toList();

        RealtimeStatsMapper.FunnelRow funnelRow = statsMapper.selectFunnel(userIds, dayAgo);
        RealtimeSnapshotView.Funnel funnel = new RealtimeSnapshotView.Funnel(
                nz(funnelRow.getViewJob()),
                nz(funnelRow.getClickJob()),
                nz(funnelRow.getSearchJob()),
                nz(funnelRow.getApplyJob()));

        List<RealtimeSnapshotView.HotJob> hotJobs = statsMapper.selectHotJobs(userIds, dayAgo)
                .stream()
                .map(row -> new RealtimeSnapshotView.HotJob(
                        row.getJobId(),
                        row.getJobName() == null ? "岗位#" + row.getJobId() : row.getJobName(),
                        row.getCompanyName(),
                        nz(row.getEventCount()),
                        nz(row.getUserCount())))
                .toList();

        List<RealtimeSnapshotView.NameValue> hotKeywords =
                statsMapper.selectHotKeywords(userIds, dayAgo).stream()
                        .map(row -> new RealtimeSnapshotView.NameValue(
                                row.getName(), nz(row.getValue())))
                        .toList();

        long impressions = nz(statsMapper.countRecommendations(userIds, dayAgo));
        RealtimeStatsMapper.RecommendationClickRow clickRow =
                statsMapper.selectRecommendationClicks(userIds, dayAgo);
        long clicks = nz(clickRow.getClicks());
        long applies = nz(clickRow.getApplies());
        double ctr = impressions > 0
                ? Math.round(clicks * 1000.0 / impressions) / 10.0
                : 0.0;
        RealtimeSnapshotView.RecommendationStats recommendation =
                new RealtimeSnapshotView.RecommendationStats(
                        impressions, clicks, applies, ctr);

        long todayEvents = nz(summary.getTodayEvents());
        boolean demoData = nz(summary.getDemoEventsToday()) > 0;
        String notice;
        if (todayEvents == 0) {
            notice = "当前数据范围内今日暂无行为事件；大屏会随学生浏览岗位、搜索和投递实时更新，不回退全校演示数据。";
        } else if (demoData) {
            notice = "当前统计包含标记为 is_demo=1 的演示种子事件，真实采集事件已同时计入。";
        } else {
            notice = null;
        }

        return new RealtimeSnapshotView(
                scopeType,
                scopeDescription,
                LocalDateTime.now(),
                todayEvents,
                nz(summary.getEvents30m()),
                nz(summary.getActiveUsersToday()),
                nz(summary.getActiveUsers30m()),
                demoData,
                "REAL",
                notice,
                trend,
                typeDistribution,
                funnel,
                hotJobs,
                hotKeywords,
                recommendation);
    }

    private List<RealtimeSnapshotView.TrendPoint> buildMinuteTrend(
            List<Long> userIds, LocalDateTime start) {
        List<RealtimeStatsMapper.MinuteCountRow> rows =
                statsMapper.selectMinuteTrend(userIds, start);
        Map<String, Long> counts = new HashMap<>();
        for (RealtimeStatsMapper.MinuteCountRow row : rows) {
            counts.put(row.getLabel(), nz(row.getCount()));
        }

        List<RealtimeSnapshotView.TrendPoint> points = new ArrayList<>(30);
        for (int i = 0; i < 30; i++) {
            String label = start.plusMinutes(i).format(MINUTE_LABEL);
            points.add(new RealtimeSnapshotView.TrendPoint(
                    label, counts.getOrDefault(label, 0L)));
        }
        return points;
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }
}
