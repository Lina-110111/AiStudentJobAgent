package com.campus.jobagent.modules.job.vo;

import java.time.LocalDateTime;

/**
 * 岗位申请记录返回结构。
 * resumeVersionNo 为投递时固定的简历版本号，便于企业按当时的简历内容筛选。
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
        Integer resumeVersionNo,
        String status,
        LocalDateTime appliedAt,
        LocalDateTime updatedAt
) {
}
