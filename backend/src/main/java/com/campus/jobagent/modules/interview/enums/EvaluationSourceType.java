/*
 * 【AI 面试训练模块】评分来源枚举
 * 功能：区分评分由大模型生成还是规则兜底生成。
 * 逻辑：AI 表示调用大模型成功，RULE 表示大模型不可用或未配置时使用本地规则评分。
 */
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
