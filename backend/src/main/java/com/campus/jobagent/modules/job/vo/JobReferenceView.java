package com.campus.jobagent.modules.job.vo;

import java.time.LocalDateTime;

/**
 * 跨模块只读岗位引用视图。
 *
 * <p>供实习模块（按 {@code jobId} 关联来源岗位）与 AI 面试模块（按 {@code jobId} 关联目标岗位）
 * 读取岗位快照，不暴露岗位模块内部实体，也不允许跨模块直接查询 {@code job_post} 表。</p>
 */
public record JobReferenceView(
        Long jobId,
        String jobName,
        Long companyId,
        String companyName,
        Long publisherId,
        String jobType,
        String city,
        String educationRequirement,
        String status,
        LocalDateTime deadline
) {

    /**
     * 岗位是否仍可被学生用于新增申请（已发布且未过截止时间）。
     */
    public boolean applyable() {
        return "PUBLISHED".equals(status)
                && (deadline == null || deadline.isAfter(LocalDateTime.now()));
    }
}
