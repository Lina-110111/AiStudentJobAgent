package com.campus.jobagent.modules.policy.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record PolicyListItemView(
        Long id,
        String title,
        Long categoryId,
        String categoryName,
        String issuingDepartment,
        LocalDate publishDate,
        String status,
        String dataSource,
        String summary,
        LocalDateTime updatedAt
) {
}
