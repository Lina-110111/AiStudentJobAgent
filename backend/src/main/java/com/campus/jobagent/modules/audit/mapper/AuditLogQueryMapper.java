package com.campus.jobagent.modules.audit.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
}
