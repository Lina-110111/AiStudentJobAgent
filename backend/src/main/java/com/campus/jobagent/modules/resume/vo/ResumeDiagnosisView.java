package com.campus.jobagent.modules.resume.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 简历诊断报告。sourceType=AI 表示真实大模型结果，
 * sourceType=RULE 表示本地规则结果，disclaimer 中会明确说明。
 */
public record ResumeDiagnosisView(
        Long id,
        Long resumeId,
        String targetPosition,
        BigDecimal score,
        List<String> advantages,
        List<String> weaknesses,
        List<String> suggestions,
        String summary,
        List<DimensionView> dimensions,
        String sourceType,
        String modelName,
        LocalDateTime createdAt,
        String disclaimer
) {

    public record DimensionView(String name, int score, String comment) {
    }
}