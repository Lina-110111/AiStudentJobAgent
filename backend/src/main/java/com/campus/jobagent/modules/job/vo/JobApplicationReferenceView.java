package com.campus.jobagent.modules.job.vo;

import java.time.LocalDateTime;

/**
 * 跨模块只读岗位申请引用视图。
 *
 * <p>供实习模块由 {@code job_id + student_id} 查询来源岗位申请，
 * 避免在实习表中重复保存 {@code application_id}。</p>
 */
public record JobApplicationReferenceView(
        Long applicationId,
        Long jobId,
        Long studentId,
        Long resumeId,
        Integer resumeVersionNo,
        String status,
        LocalDateTime appliedAt
) {
}
