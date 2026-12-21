/*
 * 【AI 面试训练模块】面试题目实体
 * 功能：对应 interview_question 表，保存场次下的题目内容与题号。
 * 逻辑：(session_id, question_order) 唯一约束保证同一场次题号不重复，查询时按题号升序展示。
 */
package com.campus.jobagent.modules.interview.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

@TableName("interview_question")
public class InterviewQuestion extends BaseEntity {

    private Long sessionId;

    private String questionContent;

    private Integer questionOrder;

    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    public String getQuestionContent() {
        return questionContent;
    }

    public void setQuestionContent(String questionContent) {
        this.questionContent = questionContent;
    }

    public Integer getQuestionOrder() {
        return questionOrder;
    }

    public void setQuestionOrder(Integer questionOrder) {
        this.questionOrder = questionOrder;
    }
}
