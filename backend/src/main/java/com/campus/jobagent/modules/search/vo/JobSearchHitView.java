package com.campus.jobagent.modules.search.vo;

import java.util.List;
import java.util.Map;

public record JobSearchHitView(
        Long id,
        String jobName,
        String jobType,
        String city,
        String educationRequirement,
        Double salaryMin,
        Double salaryMax,
        String companyName,
        Long deadline,
        Long createdAt,
        Double score,
        Map<String, List<String>> highlight
) {
}
