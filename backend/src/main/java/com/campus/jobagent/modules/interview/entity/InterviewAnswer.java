/*
 * 【AI 面试训练模块】学生答题实体
 * 功能：对应 interview_answer 表，保存某学生对某道题的答案。
 * 逻辑：(question_id, user_id) 唯一约束保证同一学生对同一题的答案只有一份，天然支持幂等写入。
 */
package com.campus.jobagent.modules.interview.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

@TableName("interview_answer")
public class InterviewAnswer extends BaseEntity {

    private Long sessionId;

    private Long questionId;

    private Long userId;

    private String answerContent;

    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getAnswerContent() {
        return answerContent;
    }

    public void setAnswerContent(String answerContent) {
        this.answerContent = answerContent;
    }
}
