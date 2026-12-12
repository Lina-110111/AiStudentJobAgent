package com.campus.jobagent.modules.interview.vo;

import java.time.LocalDateTime;

/**
 * 学生回答视图。
 */
public record AnswerView(
        Long id,
        Long questionId,
        String answerContent,
        LocalDateTime createdAt
) {
}
