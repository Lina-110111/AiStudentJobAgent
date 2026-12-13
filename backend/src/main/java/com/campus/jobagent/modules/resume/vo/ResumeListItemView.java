package com.campus.jobagent.modules.resume.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 简历列表项。parseMessage 在解析失败时给出可读原因。
 */
public record ResumeListItemView(
        Long id,
        Long userId,
        String studentName,
        String title,
        String fileName,
        String fileType,
        String status,
        String templateCode,
        String parseStatus,
        String parseMessage,
        BigDecimal latestScore,
        Integer latestVersionNo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}