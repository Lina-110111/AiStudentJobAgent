package com.campus.jobagent.modules.job.vo;

import java.time.LocalDateTime;

/**
 * 岗位申请记录返回结构。
 */
public record JobApplicationView(
        Long id,
        Long jobId,
        String jobName,
        String companyName,
        Long studentId,
        String studentName,
        String studentNo,
        Long resumeId,
        String status,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt
) {
}
