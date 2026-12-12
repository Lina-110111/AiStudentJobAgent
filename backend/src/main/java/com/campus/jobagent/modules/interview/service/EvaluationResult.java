package com.campus.jobagent.modules.interview.service;

import com.campus.jobagent.modules.interview.enums.EvaluationSourceType;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单次回答的评价结果，AI 与规则评分共用一个载体。
 */
public record EvaluationResult(
        BigDecimal logicScore,
        BigDecimal completenessScore,
        BigDecimal expressionScore,
        BigDecimal totalScore,
        String evaluation,
        List<String> suggestions,
        EvaluationSourceType sourceType,
        String modelName
) {
}
