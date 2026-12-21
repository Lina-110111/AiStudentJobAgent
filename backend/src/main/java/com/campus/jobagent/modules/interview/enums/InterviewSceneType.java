/*
 * 【AI 面试训练模块】面试场景枚举
 * 功能：定义 TECH 技术岗、MANAGEMENT 管理岗、COMPREHENSIVE 综合素质三类场景。
 * 逻辑：场景决定题目生成题库和评分提示词中的岗位描述。
 */
package com.campus.jobagent.modules.interview.enums;

/**
 * 面试场景，取值与 docs/04 系统详细设计保持一致。
 */
public enum InterviewSceneType {
    /** 技术岗：专业知识、项目经验、技术问题 */
    TECH,
    /** 管理岗：团队协作、组织协调、管理能力 */
    MANAGEMENT,
    /** 综合素质：自我介绍、沟通表达、应变能力 */
    COMPREHENSIVE
}
