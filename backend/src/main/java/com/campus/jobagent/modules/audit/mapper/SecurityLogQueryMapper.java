package com.campus.jobagent.modules.audit.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 安全日志只读查询（成员2：安全日志页面）。
 *
 * <p>只做 SELECT，不改 auth 模块的写入逻辑与表结构：
 * 登录类安全事件读 {@code auth_login_log}，异常操作读 {@code auth_operation_log}。
 * 页面只给院系管理员，因此这里所有查询都是全量范围，不做按人收敛。
 */
@Mapper
public interface SecurityLogQueryMapper {

    @Select("""
            <script>
            SELECT l.id               AS id,
                   l.user_id          AS userId,
                   u.username         AS username,
                   u.real_name        AS realName,
                   l.result           AS result,
                   l.failure_reason   AS failureReason,
                   l.ip_address       AS ipAddress,
                   l.user_agent       AS userAgent,
                   l.created_at       AS createdAt
            FROM auth_login_log l
            LEFT JOIN sys_user u ON u.id = l.user_id
            <where>
                <if test="result != null and result != ''">
                    AND l.result = #{result}
                </if>
                <if test="failureReason != null and failureReason != ''">
                    AND l.failure_reason = #{failureReason}
                </if>
                <if test="ipAddress != null and ipAddress != ''">
                    AND l.ip_address LIKE CONCAT(#{ipAddress}, '%')
                </if>
                <if test="keyword != null and keyword != ''">
                    AND (u.username LIKE CONCAT('%', #{keyword}, '%')
                         OR u.real_name LIKE CONCAT('%', #{keyword}, '%')
                         OR l.ip_address LIKE CONCAT('%', #{keyword}, '%')
                         OR l.failure_reason LIKE CONCAT('%', #{keyword}, '%')
                         OR l.user_agent LIKE CONCAT('%', #{keyword}, '%'))
                </if>
                <if test="startAt != null">
                    AND l.created_at &gt;= #{startAt}
                </if>
                <if test="endAt != null">
                    AND l.created_at &lt;= #{endAt}
                </if>
            </where>
            ORDER BY l.created_at DESC, l.id DESC
            </script>
            """)
    IPage<LoginLogRow> selectLoginAuditPage(
            Page<LoginLogRow> page,
            @Param("result") String result,
            @Param("failureReason") String failureReason,
            @Param("ipAddress") String ipAddress,
            @Param("keyword") String keyword,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    /**
     * 异常操作：只看写操作里 {@code success=false} 的记录。
     * 安全日志不做"全部操作"的重复展示，那部分在操作日志页面已经能查。
     */
    @Select("""
            <script>
            SELECT l.id                                                     AS id,
                   l.operator_user_id                                       AS operatorUserId,
                   u.username                                               AS operatorUsername,
                   u.real_name                                              AS operatorName,
                   l.operation_type                                         AS operationType,
                   l.target_type                                            AS targetType,
                   l.target_id                                              AS targetId,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.module'))     AS module,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.action'))     AS action,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.description')) AS description,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.success'))    AS successText,
                   CAST(JSON_EXTRACT(l.detail_json, '$.costMs') AS SIGNED)   AS costMs,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.traceId'))    AS traceId,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.method'))     AS method,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.error'))      AS errorMessage,
                   l.detail_json                                            AS detailJson,
                   l.ip_address                                             AS ipAddress,
                   l.user_agent                                             AS userAgent,
                   l.created_at                                             AS createdAt
            FROM auth_operation_log l
            LEFT JOIN sys_user u ON u.id = l.operator_user_id
            <where>
                AND JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.success')) = 'false'
                <if test="keyword != null and keyword != ''">
                    AND (l.operation_type LIKE CONCAT('%', #{keyword}, '%')
                         OR l.target_type LIKE CONCAT('%', #{keyword}, '%')
                         OR l.ip_address LIKE CONCAT('%', #{keyword}, '%')
                         OR u.username LIKE CONCAT('%', #{keyword}, '%')
                         OR u.real_name LIKE CONCAT('%', #{keyword}, '%')
                         OR JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.error'))
                            LIKE CONCAT('%', #{keyword}, '%'))
                </if>
                <if test="startAt != null">
                    AND l.created_at &gt;= #{startAt}
                </if>
                <if test="endAt != null">
                    AND l.created_at &lt;= #{endAt}
                </if>
            </where>
            ORDER BY l.created_at DESC, l.id DESC
            </script>
            """)
    IPage<OperationLogRow> selectFailedOperationPage(
            Page<OperationLogRow> page,
            @Param("keyword") String keyword,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    /** 今日登录统计：成功 / 失败 / 涉及账号数。 */
    @Select("""
            SELECT COALESCE(SUM(CASE WHEN result = 'SUCCESS' THEN 1 ELSE 0 END), 0) AS todaySuccess,
                   COALESCE(SUM(CASE WHEN result = 'FAILURE' THEN 1 ELSE 0 END), 0) AS todayFailed,
                   COUNT(DISTINCT user_id)                                             AS todayDistinctAccounts
            FROM auth_login_log
            WHERE created_at >= #{dayStart}
            """)
    Map<String, Object> selectLoginStats(@Param("dayStart") LocalDateTime dayStart);

    /** 今日写操作失败次数。 */
    @Select("""
            SELECT COUNT(*)
            FROM auth_operation_log
            WHERE created_at >= #{dayStart}
              AND JSON_UNQUOTE(JSON_EXTRACT(detail_json, '$.success')) = 'false'
            """)
    Long selectFailedOperationCount(@Param("dayStart") LocalDateTime dayStart);

    /** 今日失败原因分布（最多 5 条）。 */
    @Select("""
            SELECT failure_reason AS reason, COUNT(*) AS count
            FROM auth_login_log
            WHERE created_at >= #{dayStart}
              AND result = 'FAILURE'
              AND failure_reason IS NOT NULL
            GROUP BY failure_reason
            ORDER BY count DESC
            LIMIT 5
            """)
    List<Map<String, Object>> selectFailureReasons(@Param("dayStart") LocalDateTime dayStart);

    /**
     * 可疑来源 IP：窗口期内失败次数达到阈值的 IP。
     * 阈值由调用方传入，便于以后调参；排序按失败次数倒序，最多 5 条。
     */
    @Select("""
            SELECT ip_address          AS ipAddress,
                   COUNT(*)            AS failedCount,
                   COUNT(DISTINCT user_id) AS accountCount
            FROM auth_login_log
            WHERE created_at >= #{since}
              AND result = 'FAILURE'
              AND ip_address IS NOT NULL
            GROUP BY ip_address
            HAVING COUNT(*) >= #{threshold}
            ORDER BY failedCount DESC
            LIMIT 5
            """)
    List<Map<String, Object>> selectSuspiciousIps(@Param("since") LocalDateTime since,
                                                  @Param("threshold") long threshold);
}
