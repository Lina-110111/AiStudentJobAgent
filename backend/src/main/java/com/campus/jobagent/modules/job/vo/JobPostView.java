package com.campus.jobagent.modules.job.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 岗位列表与详情返回结构。
 */
public record JobPostView(
        Long id,
        Long companyId,
        String companyName,
        Long publisherId,
        String jobName,
        String jobType,
        String city,
        String educationRequirement,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        String jobDescription,
        String requirements,
        LocalDateTime deadline,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean applied,
        BigDecimal matchScore
) {
}
