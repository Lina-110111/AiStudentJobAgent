package com.campus.jobagent.modules.resume.enums;

/**
 * 内置简历模板。模板只影响前端排版，不改变结构化内容，
 * 因此不需要单独的模板表，模板编码保存在 resume_version.content_json 中。
 */
public enum ResumeTemplate {

    CLASSIC("经典商务", "单栏、深色标题，适合国企、事业单位与银行类岗位", "通用岗位、正式场合", "#193a5b"),
    MODERN("现代简约", "左右双栏、强调留白与色块，适合互联网产品与运营岗位", "产品、运营、市场类岗位", "#2f7d7d"),
    TECH("技术研发", "技能前置、项目优先，突出技术栈与项目产出", "研发、测试、数据类岗位", "#3b5bdb");

    private final String templateName;

    private final String description;

    private final String suitableFor;

    private final String accentColor;

    ResumeTemplate(String templateName, String description, String suitableFor, String accentColor) {
        this.templateName = templateName;
        this.description = description;
        this.suitableFor = suitableFor;
        this.accentColor = accentColor;
    }

    public String getTemplateName() {
        return templateName;
    }

    public String getDescription() {
        return description;
    }

    public String getSuitableFor() {
        return suitableFor;
    }

    public String getAccentColor() {
        return accentColor;
    }

    public static ResumeTemplate parse(String code) {
        if (code == null || code.isBlank()) {
            return CLASSIC;
        }
        try {
            return ResumeTemplate.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            return CLASSIC;
        }
    }
}