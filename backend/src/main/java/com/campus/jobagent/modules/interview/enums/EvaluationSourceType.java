package com.campus.jobagent.modules.interview.enums;

/**
 * 评分来源类型，用于区分大模型评分与规则降级评分。
 */
public enum EvaluationSourceType {
    /** 大模型生成 */
    AI,
    /** 规则降级生成 */
    RULE,
    /** 大模型与规则混合 */
    HYBRID
}
