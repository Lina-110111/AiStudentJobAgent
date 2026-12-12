package com.campus.jobagent.modules.interview.vo;

import java.math.BigDecimal;

/**
 * 单次回答的评分视图。
 */
public record EvaluationView(
        Long evaluationId,
        Long answerId,
        BigDecimal logicScore,
        BigDecimal completenessScore,
        BigDecimal expressionScore,
        BigDecimal totalScore,
        String evaluation,
        String suggestions,
        String sourceType,
        String modelName
) {
}
