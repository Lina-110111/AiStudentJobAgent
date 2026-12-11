package com.campus.jobagent.modules.policy.vo;

public record PolicyCategoryView(
        Long id,
        String categoryName,
        String description,
        long policyCount
) {
}
