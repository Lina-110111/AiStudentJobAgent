package com.campus.jobagent.modules.audit.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 登录日志查询条件（成员2：文件安全与日志）。
 *
 * <p>与操作日志一致：时间用字符串接收、服务层宽松解析；
 * {@code userId} 只在管理员 / 辅导员的全量视图里生效，
 * 企业 HR 与学生传了也会被强制改成当前登录用户。
 */
public record LoginLogQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        Integer size,

        /** 用户 id，精确匹配。 */
        Long userId,

        /** 结果：SUCCESS 或 FAILURE。 */
        String result,

        /** 关键字：账号 / 姓名 / IP / 失败原因 / UA 模糊匹配。 */
        String keyword,

        /** 起始时间，含。 */
        String startTime,

        /** 结束时间，含。 */
        String endTime
) {
}
