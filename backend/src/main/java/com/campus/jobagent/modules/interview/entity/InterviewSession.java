/*
 * 【AI 面试训练模块】面试训练场次实体
 * 功能：对应 interview_session 表，记录一次训练的所属学生、岗位、场景、状态、题量与起止时间。
 * 逻辑：状态由 IN_PROGRESS 流转到 FINISHED，全部题目答完并评分后由 Service 刷新。
 */
package com.campus.jobagent.modules.interview.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;
import com.campus.jobagent.modules.interview.enums.InterviewSceneType;
import com.campus.jobagent.modules.interview.enums.InterviewStatus;

import java.time.LocalDateTime;

@TableName("interview_session")
public class InterviewSession extends BaseEntity {

    private Long userId;

    private Long jobId;

    private InterviewSceneType sceneType;

    private String position;

    private InterviewStatus status;

    private Integer questionCount;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public InterviewSceneType getSceneType() {
        return sceneType;
    }

    public void setSceneType(InterviewSceneType sceneType) {
        this.sceneType = sceneType;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public InterviewStatus getStatus() {
        return status;
    }

    public void setStatus(InterviewStatus status) {
        this.status = status;
    }

    public Integer getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Integer questionCount) {
        this.questionCount = questionCount;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }
}
