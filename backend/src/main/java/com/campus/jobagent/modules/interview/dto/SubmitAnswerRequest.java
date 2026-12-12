package com.campus.jobagent.modules.interview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 提交面试回答的请求体。
 */
public record SubmitAnswerRequest(
        @NotNull(message = "问题ID不能为空")
        Long questionId,

        @NotBlank(message = "回答内容不能为空")
        @Size(max = 5000, message = "回答内容不能超过 5000 字")
        String answerContent
) {
}
