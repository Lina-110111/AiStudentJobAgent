package com.campus.jobagent.modules.job.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;
import com.campus.jobagent.modules.job.enums.ApplicationStatus;

import java.time.LocalDateTime;

@TableName("job_application")
public class JobApplication extends BaseEntity {

    private Long jobId;

    private Long studentId;

    private Long resumeId;

    private Integer resumeVersionNo;

    private ApplicationStatus status;

    private LocalDateTime appliedAt;

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public Integer getResumeVersionNo() {
        return resumeVersionNo;
    }

    public void setResumeVersionNo(Integer resumeVersionNo) {
        this.resumeVersionNo = resumeVersionNo;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
    }

    public LocalDateTime getAppliedAt() {
        return appliedAt;
    }

    public void setAppliedAt(LocalDateTime appliedAt) {
        this.appliedAt = appliedAt;
    }
}
