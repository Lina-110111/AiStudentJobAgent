package com.campus.jobagent.modules.resume.service;

import java.util.List;

/**
 * 诊断报告内容，序列化后保存到 resume_diagnosis.report_json。
 */
public record DiagnosisReport(
        List<String> advantages,
        List<String> weaknesses,
        List<String> suggestions,
        String summary,
        List<Dimension> dimensions,
        String disclaimer
) {

    public DiagnosisReport {
        advantages = advantages == null ? List.of() : List.copyOf(advantages);
        weaknesses = weaknesses == null ? List.of() : List.copyOf(weaknesses);
        suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
        dimensions = dimensions == null ? List.of() : List.copyOf(dimensions);
    }

    public record Dimension(String name, int score, String comment) {
    }
}