/*
 * 【AI 面试训练模块】面试报告视图
 * 功能：包含场次信息、作答与评分统计、四维平均分、去重后的汇总建议和逐题明细。
 * 逻辑：由 Service 遍历题目、答案、评分三张表聚合，平均分按已评分题目数计算。
 */
package com.campus.jobagent.modules.interview.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 面试训练报告视图，用于报告页展示三维评分与逐题回顾。
 */
public record InterviewReportView(
        Long sessionId,
        String sceneType,
        String position,
        String status,
        Integer questionCount,
        Integer answeredCount,
        Integer evaluatedCount,
        BigDecimal logicScore,
        BigDecimal completenessScore,
        BigDecimal expressionScore,
        BigDecimal totalScore,
        List<String> suggestions,
        List<QuestionReportView> questions,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
}
