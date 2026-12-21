package com.campus.jobagent.modules.audit.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 操作日志中心查询条件（成员2：文件安全与日志）。
 *
 * <p>时间参数用字符串接收，服务层做宽松解析，前端可以直接传
 * {@code 2026-12-20 00:00:00}、{@code 2026-12-20T00:00:00} 或 {@code 2026-12-20}，
 * 避免日期选择器格式与后端绑定的强耦合。
 */
public record OperationLogQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        Integer size,

        /** 操作人用户 id，精确匹配。 */
        Long operatorUserId,

        /** 操作类型，精确匹配，如 FILE.INIT_CHUNK_UPLOAD。 */
        String operationType,

        /** 目标类型，精确匹配，如 file / resume。 */
        String targetType,

        /** 结果：SUCCESS 或 FAILURE（也兼容 true / false）。 */
        String result,

        /** 关键字：操作类型、IP、用户账号/姓名、TraceId 模糊匹配。 */
        String keyword,

        /** 起始时间，含。 */
        String startTime,

        /** 结束时间，含。 */
        String endTime
) {
}
