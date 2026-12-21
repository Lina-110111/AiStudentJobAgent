package com.campus.jobagent.modules.behavior.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 实时数据大屏聚合查询。
 * 所有查询都必须传入 DataScopeService 解析出的可访问用户集合，
 * 不提供“无条件全校统计”入口。
 */
@Mapper
public interface RealtimeStatsMapper {

    @Select("""
            <script>
            SELECT COUNT(*) AS todayEvents,
                   COALESCE(SUM(CASE WHEN event_time &gt;= #{halfHourAgo}
                                     THEN 1 ELSE 0 END), 0) AS events30m,
                   COUNT(DISTINCT CASE WHEN event_time &gt;= #{dayStart}
                                      THEN user_id END) AS activeUsersToday,
                   COUNT(DISTINCT CASE WHEN event_time &gt;= #{halfHourAgo}
                                      THEN user_id END) AS activeUsers30m,
                   COALESCE(SUM(CASE WHEN is_demo = 1 THEN 1 ELSE 0 END), 0) AS demoEventsToday
            FROM user_behavior_event
            WHERE event_time &gt;= #{dayStart}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    SummaryRow selectSummary(@Param("userIds") List<Long> userIds,
                             @Param("dayStart") LocalDateTime dayStart,
                             @Param("halfHourAgo") LocalDateTime halfHourAgo);

    @Select("""
            <script>
            SELECT DATE_FORMAT(event_time, '%Y-%m-%d %H:%i') AS minuteKey,
                   DATE_FORMAT(event_time, '%H:%i') AS label,
                   COUNT(*) AS count
            FROM user_behavior_event
            WHERE event_time &gt;= #{since}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            GROUP BY DATE_FORMAT(event_time, '%Y-%m-%d %H:%i'),
                     DATE_FORMAT(event_time, '%H:%i')
            ORDER BY DATE_FORMAT(event_time, '%Y-%m-%d %H:%i')
            </script>
            """)
    List<MinuteCountRow> selectMinuteTrend(@Param("userIds") List<Long> userIds,
                                           @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT event_type AS name, COUNT(*) AS value
            FROM user_behavior_event
            WHERE event_time &gt;= #{since}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            GROUP BY event_type
            ORDER BY value DESC
            </script>
            """)
    List<NameValueRow> selectTypeDistribution(@Param("userIds") List<Long> userIds,
                                              @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT
                COALESCE(SUM(event_type = 'VIEW_JOB'), 0) AS viewJob,
                COALESCE(SUM(event_type = 'CLICK_JOB'), 0) AS clickJob,
                COALESCE(SUM(event_type = 'SEARCH_JOB'), 0) AS searchJob,
                COALESCE(SUM(event_type = 'APPLY_JOB'), 0) AS applyJob
            FROM user_behavior_event
            WHERE event_time &gt;= #{since}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    FunnelRow selectFunnel(@Param("userIds") List<Long> userIds,
                           @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT e.target_id AS jobId,
                   j.job_name AS jobName,
                   c.company_name AS companyName,
                   COUNT(*) AS eventCount,
                   COUNT(DISTINCT e.user_id) AS userCount
            FROM user_behavior_event e
            LEFT JOIN job_post j ON j.id = e.target_id
            LEFT JOIN company c ON c.id = j.company_id
            WHERE e.target_type = 'JOB'
              AND e.event_type IN ('VIEW_JOB', 'CLICK_JOB', 'APPLY_JOB')
              AND e.event_time &gt;= #{since}
              AND e.user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            GROUP BY e.target_id, j.job_name, c.company_name
            ORDER BY eventCount DESC
            LIMIT 10
            </script>
            """)
    List<HotJobRow> selectHotJobs(@Param("userIds") List<Long> userIds,
                                  @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT keyword AS name, COUNT(*) AS value
            FROM user_behavior_event
            WHERE event_type = 'SEARCH_JOB'
              AND keyword IS NOT NULL AND keyword != ''
              AND event_time &gt;= #{since}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            GROUP BY keyword
            ORDER BY value DESC
            LIMIT 10
            </script>
            """)
    List<NameValueRow> selectHotKeywords(@Param("userIds") List<Long> userIds,
                                         @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM job_recommendation
            WHERE created_at &gt;= #{since}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    Long countRecommendations(@Param("userIds") List<Long> userIds,
                              @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT
                COALESCE(SUM(event_type IN ('CLICK_JOB', 'VIEW_JOB')), 0) AS clicks,
                COALESCE(SUM(event_type = 'APPLY_JOB'), 0) AS applies
            FROM user_behavior_event
            WHERE source = 'RECOMMEND'
              AND event_time &gt;= #{since}
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    RecommendationClickRow selectRecommendationClicks(
            @Param("userIds") List<Long> userIds,
            @Param("since") LocalDateTime since);

    /**
     * 查询拥有实时大屏访问权的辅导员/院系管理员用户ID，
     * 供 WebSocket 快照推送枚举接收人；数据范围仍由 Service 层逐个解析。
     */
    @Select("""
            SELECT DISTINCT ur.user_id
            FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id
            JOIN sys_user u ON u.id = ur.user_id
            WHERE r.role_code IN ('COUNSELOR', 'COLLEGE_ADMIN')
              AND r.status = 1 AND r.deleted = 0
              AND u.status = 1 AND u.deleted = 0
            """)
    List<Long> selectDashboardRecipientIds();

    // ---------------- 投影行 ----------------

    class SummaryRow {
        private Long todayEvents;
        private Long events30m;
        private Long activeUsersToday;
        private Long activeUsers30m;
        private Long demoEventsToday;

        public Long getTodayEvents() { return todayEvents; }
        public void setTodayEvents(Long v) { this.todayEvents = v; }
        public Long getEvents30m() { return events30m; }
        public void setEvents30m(Long v) { this.events30m = v; }
        public Long getActiveUsersToday() { return activeUsersToday; }
        public void setActiveUsersToday(Long v) { this.activeUsersToday = v; }
        public Long getActiveUsers30m() { return activeUsers30m; }
        public void setActiveUsers30m(Long v) { this.activeUsers30m = v; }
        public Long getDemoEventsToday() { return demoEventsToday; }
        public void setDemoEventsToday(Long v) { this.demoEventsToday = v; }
    }

    class MinuteCountRow {
        private String minuteKey;
        private String label;
        private Long count;

        public String getMinuteKey() { return minuteKey; }
        public void setMinuteKey(String minuteKey) { this.minuteKey = minuteKey; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public Long getCount() { return count; }
        public void setCount(Long count) { this.count = count; }
    }

    class NameValueRow {
        private String name;
        private Long value;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Long getValue() { return value; }
        public void setValue(Long value) { this.value = value; }
    }

    class FunnelRow {
        private Long viewJob;
        private Long clickJob;
        private Long searchJob;
        private Long applyJob;

        public Long getViewJob() { return viewJob; }
        public void setViewJob(Long v) { this.viewJob = v; }
        public Long getClickJob() { return clickJob; }
        public void setClickJob(Long v) { this.clickJob = v; }
        public Long getSearchJob() { return searchJob; }
        public void setSearchJob(Long v) { this.searchJob = v; }
        public Long getApplyJob() { return applyJob; }
        public void setApplyJob(Long v) { this.applyJob = v; }
    }

    class HotJobRow {
        private String jobId;
        private String jobName;
        private String companyName;
        private Long eventCount;
        private Long userCount;

        public String getJobId() { return jobId; }
        public void setJobId(String jobId) { this.jobId = jobId; }
        public String getJobName() { return jobName; }
        public void setJobName(String jobName) { this.jobName = jobName; }
        public String getCompanyName() { return companyName; }
        public void setCompanyName(String companyName) { this.companyName = companyName; }
        public Long getEventCount() { return eventCount; }
        public void setEventCount(Long v) { this.eventCount = v; }
        public Long getUserCount() { return userCount; }
        public void setUserCount(Long v) { this.userCount = v; }
    }

    class RecommendationClickRow {
        private Long clicks;
        private Long applies;

        public Long getClicks() { return clicks; }
        public void setClicks(Long clicks) { this.clicks = clicks; }
        public Long getApplies() { return applies; }
        public void setApplies(Long applies) { this.applies = applies; }
    }
}
