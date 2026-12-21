package com.campus.jobagent.modules.audit.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 安全日志查询条件（成员2：安全日志页面）。
 *
 * <p>安全日志是管理员视角的"安全事件审计"视图，数据源与操作日志 / 登录日志同库：
 * <ul>
 *   <li>{@code auth_login_log}：登录成功、失败（含失败原因、IP、UA）；</li>
 *   <li>{@code auth_operation_log}：写操作里 {@code success=false} 的异常操作。</li>
 * </ul>
 * 只有院系管理员可访问，没有"本人范围"的收敛问题，因此这里不接收 userId，
 * 需要按人查时用关键字匹配账号或姓名。
 */
public record SecurityEventQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        Integer size,

        /** 结果：SUCCESS / FAILURE；异常操作固定只看失败，传值无效。 */
        String result,

        /** 失败原因枚举名，如 INVALID_CREDENTIALS、ACCOUNT_LOCKED。 */
        String failureReason,

        /** IP 精确 / 前缀匹配。 */
        String ipAddress,

        /** 关键字：账号 / 姓名 / IP / 失败原因 / UA / 接口 / 错误信息模糊匹配。 */
        String keyword,

        /** 起始时间，含。 */
        String startTime,

        /** 结束时间，含。 */
        String endTime
) {
}
