/*
 * 【AI 面试训练模块】单题评分实体
 * 功能：对应 interview_evaluation 表，保存逻辑性、完整性、表达力、总分、评语、建议与评分来源。
 * 逻辑：answer_id 唯一约束保证一题只有一份评分；并发插入冲突时 Service 捕获并返回已有评分，避免前端 500。
 */
package com.campus.jobagent.modules.interview.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;
import com.campus.jobagent.modules.interview.enums.EvaluationSourceType;

import java.math.BigDecimal;

@TableName("interview_evaluation")
public class InterviewEvaluation extends BaseEntity {

    private Long sessionId;

    private Long answerId;

    private BigDecimal logicScore;

    private BigDecimal completenessScore;

    private BigDecimal expressionScore;

    private BigDecimal totalScore;

    private String evaluation;

    private String suggestions;

    private EvaluationSourceType sourceType;

    private String modelName;

    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    public Long getAnswerId() {
        return answerId;
    }

    public void setAnswerId(Long answerId) {
        this.answerId = answerId;
    }

    public BigDecimal getLogicScore() {
        return logicScore;
    }

    public void setLogicScore(BigDecimal logicScore) {
        this.logicScore = logicScore;
    }

    public BigDecimal getCompletenessScore() {
        return completenessScore;
    }

    public void setCompletenessScore(BigDecimal completenessScore) {
        this.completenessScore = completenessScore;
    }

    public BigDecimal getExpressionScore() {
        return expressionScore;
    }

    public void setExpressionScore(BigDecimal expressionScore) {
        this.expressionScore = expressionScore;
    }

    public BigDecimal getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(BigDecimal totalScore) {
        this.totalScore = totalScore;
    }

    public String getEvaluation() {
        return evaluation;
    }

    public void setEvaluation(String evaluation) {
        this.evaluation = evaluation;
    }

    public String getSuggestions() {
        return suggestions;
    }

    public void setSuggestions(String suggestions) {
        this.suggestions = suggestions;
    }

    public EvaluationSourceType getSourceType() {
        return sourceType;
    }

    public void setSourceType(EvaluationSourceType sourceType) {
        this.sourceType = sourceType;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }
}
