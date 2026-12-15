package com.campus.jobagent.modules.internship.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record InternshipListItemView(
        Long id,
        Long studentId,
        String studentName,
        String studentNo,
        String className,
        String companyName,
        String positionName,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        String currentNodeName,
        LocalDateTime createdAt,
        Long companyId,
        Long jobId
) {
}
