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
