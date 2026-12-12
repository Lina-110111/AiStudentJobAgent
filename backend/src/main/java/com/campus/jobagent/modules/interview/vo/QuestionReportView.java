package com.campus.jobagent.modules.interview.vo;

import java.math.BigDecimal;

/**
 * 报告中的单题回顾。
 */
public record QuestionReportView(
        Long questionId,
        Integer questionOrder,
        String questionContent,
        String answerContent,
        BigDecimal logicScore,
        BigDecimal completenessScore,
        BigDecimal expressionScore,
        BigDecimal totalScore,
        String evaluation,
        String suggestions,
        String sourceType
) {
}
