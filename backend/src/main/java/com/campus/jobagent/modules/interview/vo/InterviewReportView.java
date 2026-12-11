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
