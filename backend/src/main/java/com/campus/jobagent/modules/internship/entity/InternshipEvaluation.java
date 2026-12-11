package com.campus.jobagent.modules.internship.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;
import com.campus.jobagent.modules.internship.enums.EvaluationType;

import java.math.BigDecimal;

@TableName("internship_evaluation")
public class InternshipEvaluation extends BaseEntity {

    private Long internshipId;

    private Long evaluatorId;

    private EvaluationType evaluatorType;

    private BigDecimal score;

    private String comment;

    public Long getInternshipId() {
        return internshipId;
    }

    public void setInternshipId(Long internshipId) {
        this.internshipId = internshipId;
    }

    public Long getEvaluatorId() {
        return evaluatorId;
    }

    public void setEvaluatorId(Long evaluatorId) {
        this.evaluatorId = evaluatorId;
    }

    public EvaluationType getEvaluatorType() {
        return evaluatorType;
    }

    public void setEvaluatorType(EvaluationType evaluatorType) {
        this.evaluatorType = evaluatorType;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
