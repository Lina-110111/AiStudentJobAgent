/*
 * 【AI 面试训练模块】答题页题目视图
 * 功能：返回题号、题干、是否已答以及已答内容。
 * 逻辑：前端据此定位第一道未答题并回填答案。
 */
package com.campus.jobagent.modules.interview.vo;

/**
 * 面试问题视图，附带当前学生的作答状态。
 */
public record QuestionView(
        Long id,
        Integer questionOrder,
        String questionContent,
        boolean answered,
        String answerContent
) {
}
