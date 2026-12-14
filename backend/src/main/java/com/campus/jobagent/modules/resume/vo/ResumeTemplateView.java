package com.campus.jobagent.modules.resume.vo;

/**
 * 内置简历模板选项。
 */
public record ResumeTemplateView(
        String code,
        String name,
        String description,
        String suitableFor,
        String accentColor
) {
}