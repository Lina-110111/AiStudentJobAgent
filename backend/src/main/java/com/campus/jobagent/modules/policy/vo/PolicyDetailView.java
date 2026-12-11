package com.campus.jobagent.modules.policy.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record PolicyDetailView(
        Long id,
        Long categoryId,
        String categoryName,
        String title,
        String issuingDepartment,
        LocalDate publishDate,
        String content,
        String sourceUrl,
        String status,
        String dataSource,
        long chunkCount,
        LocalDateTime updatedAt
) {
}
