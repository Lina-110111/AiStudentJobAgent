package com.campus.jobagent.modules.resume.enums;

/**
 * 诊断结果来源，用于区分真实大模型结果与本地规则结果。
 */
public enum DiagnosisSourceType {
    AI,
    RULE,
    HYBRID
}