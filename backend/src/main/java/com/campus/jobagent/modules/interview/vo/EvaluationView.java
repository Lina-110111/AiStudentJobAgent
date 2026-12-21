/*
 * 【AI 面试训练模块】单题评分返回视图
 * 功能：返回三维分数、总分、评语、建议与评分来源。
 * 逻辑：答题页据此展示单题反馈，报告页汇总多个该结构。
 */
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
