/*
 * 【AI 面试训练模块】评分请求参数
 * 功能：只携带待评分的 answerId。
 * 逻辑：后端据此校验回答是否属于当前场次与当前学生，再执行评分。
 */
package com.campus.jobagent.modules.interview.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 触发 AI 评分的请求体。
 */
public record EvaluateRequest(
        @NotNull(message = "回答ID不能为空")
        Long answerId
) {
}
