/*
 * 【AI 面试训练模块】提交答题请求参数
 * 功能：接收题目 ID 与答案内容。
 * 逻辑：答案内容非空校验；同一题重复提交会覆盖旧答案并删除旧评分，保证重新作答后能重新评分。
 */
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
