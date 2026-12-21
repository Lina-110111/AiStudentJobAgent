/*
 * 【AI 面试训练模块】创建训练请求参数
 * 功能：接收场景类型、岗位名称、关联岗位 ID 和题目数量。
 * 逻辑：题目数量为空时后端默认 5 题；传了岗位 ID 会用岗位名覆盖手填的岗位名称。
 */
package com.campus.jobagent.modules.interview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 创建面试训练的请求体。
 */
public record CreateSessionRequest(
        @NotBlank(message = "面试场景不能为空")
        String sceneType,

        @Size(max = 150, message = "目标岗位不能超过 150 字")
        String position,

        @Min(value = 3, message = "面试题量不能少于 3 题")
        @Max(value = 10, message = "面试题量不能超过 10 题")
        Integer questionCount,

        @Positive(message = "岗位 ID 必须为正数")
        Long jobId
) {
}
