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
