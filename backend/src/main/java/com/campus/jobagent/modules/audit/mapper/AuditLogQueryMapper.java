package com.campus.jobagent.modules.audit.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.LoginLogSummary;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 操作日志中心只读查询（成员2：文件安全与日志）。
 *
 * <p>只做 SELECT，不碰 auth 模块已有的写入逻辑与实体，避免多人改同一份 Mapper。
 */
@Mapper
public interface AuditLogQueryMapper {

    String SUCCESS_EXPR = "JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.success'))";

    @Select("""
            <script>
            SELECT l.id                                                    AS id,
                   l.operator_user_id                                      AS operatorUserId,
                   u.username                                              AS operatorUsername,
                   u.real_name                                             AS operatorName,
                   l.operation_type                                        AS operationType,
                   l.target_type                                           AS targetType,
                   l.target_id                                             AS targetId,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.module'))   AS module,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.action'))   AS action,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.description')) AS description,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.success'))  AS successText,
                   CAST(JSON_EXTRACT(l.detail_json, '$.costMs') AS SIGNED) AS costMs,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.traceId'))  AS traceId,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.method'))   AS method,
                   JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.error'))    AS errorMessage,
                   l.detail_json                                           AS detailJson,
                   l.ip_address                                            AS ipAddress,
                   l.user_agent                                            AS userAgent,
                   l.created_at                                            AS createdAt
            FROM auth_operation_log l
            LEFT JOIN sys_user u ON u.id = l.operator_user_id
            <where>
                <if test="operatorUserId != null">
                    AND l.operator_user_id = #{operatorUserId}
                </if>
                <if test="operationType != null and operationType != ''">
                    AND l.operation_type = #{operationType}
                </if>
                <if test="targetType != null and targetType != ''">
                    AND l.target_type = #{targetType}
                </if>
                <if test="successFlag != null and successFlag != ''">
                    AND JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.success')) = #{successFlag}
                </if>
                <if test="keyword != null and keyword != ''">
                    AND (l.operation_type LIKE CONCAT('%', #{keyword}, '%')
                         OR l.target_type LIKE CONCAT('%', #{keyword}, '%')
                         OR l.ip_address LIKE CONCAT('%', #{keyword}, '%')
                         OR u.username LIKE CONCAT('%', #{keyword}, '%')
                         OR u.real_name LIKE CONCAT('%', #{keyword}, '%')
                         OR JSON_UNQUOTE(JSON_EXTRACT(l.detail_json, '$.traceId')) LIKE CONCAT('%', #{keyword}, '%'))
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
    IPage<OperationLogRow> selectLogPage(
            Page<OperationLogRow> page,
            @Param("operatorUserId") Long operatorUserId,
            @Param("operationType") String operationType,
            @Param("targetType") String targetType,
            @Param("successFlag") String successFlag,
            @Param("keyword") String keyword,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    /**
     * 顶部统计。{@code operatorUserId} 非空时只统计该用户自己的日志
     * （学生 / 企业 HR 只能看本人范围，统计口径必须跟着收敛，否则会泄露全校操作量）。
     */
    @Select("""
            <script>
            SELECT COUNT(*) AS totalAll,
                   COALESCE(SUM(CASE WHEN created_at &gt;= #{dayStart} THEN 1 ELSE 0 END), 0) AS todayTotal,
                   COALESCE(SUM(CASE WHEN created_at &gt;= #{dayStart}
                                      AND JSON_UNQUOTE(JSON_EXTRACT(detail_json, '$.success')) = 'false'
                                     THEN 1 ELSE 0 END), 0) AS todayFailed,
                   COALESCE(ROUND(AVG(CASE WHEN created_at &gt;= #{dayStart}
                                           THEN CAST(JSON_EXTRACT(detail_json, '$.costMs') AS SIGNED) END), 1), 0) AS todayAvgCostMs
            FROM auth_operation_log
            <where>
                <if test="operatorUserId != null">
                    AND operator_user_id = #{operatorUserId}
                </if>
            </where>
            </script>
            """)
    OperationLogSummary selectSummary(@Param("dayStart") LocalDateTime dayStart,
                                      @Param("operatorUserId") Long operatorUserId);

    /**
     * 登录日志分页（只读 {@code auth_login_log}，不碰 auth 模块的写入逻辑）。
     *
     * <p>表里只存账号的 HMAC 摘要，不存明文账号，所以账号/姓名靠 {@code sys_user} 关联；
     * 账号不存在导致的失败行 userId 为空，LEFT JOIN 后前端显示"未知账号"。
     */
    @Select("""
            <script>
            SELECT l.id                                AS id,
                   l.user_id                           AS userId,
                   u.username                          AS username,
                   u.real_name                         AS realName,
                   l.result                            AS result,
                   l.failure_reason                    AS failureReason,
                   l.ip_address                        AS ipAddress,
                   l.user_agent                        AS userAgent,
                   l.created_at                        AS createdAt
            FROM auth_login_log l
            LEFT JOIN sys_user u ON u.id = l.user_id
            <where>
                <if test="userId != null">
                    AND l.user_id = #{userId}
                </if>
                <if test="result != null and result != ''">
                    AND l.result = #{result}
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
    IPage<LoginLogRow> selectLoginPage(
            Page<LoginLogRow> page,
            @Param("userId") Long userId,
            @Param("result") String result,
            @Param("keyword") String keyword,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);

    /**
     * 登录日志顶部统计。{@code userId} 非空时只统计该账号自己的登录记录，
     * 与列表、操作日志的收敛口径保持一致。
     */
    @Select("""
            <script>
            SELECT COUNT(*) AS totalAll,
                   COALESCE(SUM(CASE WHEN created_at &gt;= #{dayStart} THEN 1 ELSE 0 END), 0) AS todayTotal,
                   COALESCE(SUM(CASE WHEN created_at &gt;= #{dayStart} AND result = 'FAILURE'
                                     THEN 1 ELSE 0 END), 0) AS todayFailed,
                   COUNT(DISTINCT CASE WHEN created_at &gt;= #{dayStart} THEN user_id END) AS todayDistinctUsers
            FROM auth_login_log
            <where>
                <if test="userId != null">
                    AND user_id = #{userId}
                </if>
            </where>
            </script>
            """)
    LoginLogSummary selectLoginSummary(@Param("dayStart") LocalDateTime dayStart,
                                       @Param("userId") Long userId);
}
