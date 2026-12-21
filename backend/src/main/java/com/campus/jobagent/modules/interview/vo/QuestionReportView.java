/*
 * 【AI 面试训练模块】报告单题明细视图
 * 功能：展示单题题目、学生答案、各维度得分、评语、建议与评分来源。
 * 逻辑：未作答或未评分的字段返回 null，前端据此展示“未作答/未评分”。
 */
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
