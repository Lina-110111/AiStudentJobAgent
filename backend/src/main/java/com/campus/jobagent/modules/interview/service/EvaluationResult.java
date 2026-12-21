/*
 * 【AI 面试训练模块】评分结果值对象
 * 功能：承载单题评分的三维分数、总分、评语、建议列表、来源类型与模型名。
 * 逻辑：AI 评分与规则评分返回同一结构，Service 不需要区分来源即可落库。
 */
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
