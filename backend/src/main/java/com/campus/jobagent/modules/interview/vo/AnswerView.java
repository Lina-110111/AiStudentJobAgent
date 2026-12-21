/*
 * 【AI 面试训练模块】答题返回视图
 * 功能：返回答案 ID、题目 ID、答案内容与创建时间。
 * 逻辑：前端保存答案后用该结构回填当前题目状态。
 */
package com.campus.jobagent.modules.interview.vo;

import java.time.LocalDateTime;

/**
 * 学生回答视图。
 */
public record AnswerView(
        Long id,
        Long questionId,
        String answerContent,
        LocalDateTime createdAt
) {
}
