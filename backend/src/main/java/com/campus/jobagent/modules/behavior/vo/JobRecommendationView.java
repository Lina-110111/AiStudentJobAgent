package com.campus.jobagent.modules.behavior.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单个推荐岗位卡片。
 */
public record JobRecommendationView(
        Long jobId,
        String jobName,
        String companyName,
        String city,
        String jobType,
        String educationRequirement,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        BigDecimal score,
        String strategy,
        List<String> reasons
) {
}
