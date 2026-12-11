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
