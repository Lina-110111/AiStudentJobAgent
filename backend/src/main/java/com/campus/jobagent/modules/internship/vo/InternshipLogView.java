package com.campus.jobagent.modules.internship.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record InternshipLogView(
        Long id,
        Long internshipId,
        String studentName,
        LocalDate logDate,
        String content,
        String reviewComment,
        String reviewerName,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt
) {
}
