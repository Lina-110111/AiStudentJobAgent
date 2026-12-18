package com.campus.jobagent.modules.search.document;

/**
 * 岗位全文检索文档。时间字段统一用 epoch 毫秒（Long）写入，
 * 避免 Jackson 日期格式与 ES date 格式不一致导致写入失败。
 */
public record JobPostDocument(
        Long id,
        String jobName,
        String jobType,
        String city,
        String educationRequirement,
        Double salaryMin,
        Double salaryMax,
        String jobDescription,
        String requirements,
        String status,
        Long companyId,
        String companyName,
        Long deadline,
        Long createdAt,
        Long updatedAt
) {
}
