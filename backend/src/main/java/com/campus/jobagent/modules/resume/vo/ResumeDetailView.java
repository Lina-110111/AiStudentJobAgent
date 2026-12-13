package com.campus.jobagent.modules.resume.vo;

import com.campus.jobagent.modules.resume.dto.ResumeContent;

import java.time.LocalDateTime;

/**
 * 简历详情。content 为最近一次保存版本的结构化内容，
 * rawText 为最近一次成功解析的原文，供诊断与人工核对使用。
 */
public record ResumeDetailView(
        Long id,
        Long userId,
        String studentName,
        String title,
        String fileName,
        String fileType,
        String status,
        String templateCode,
        ResumeContent content,
        Integer latestVersionNo,
        String rawText,
        String parseStatus,
        String parseMessage,
        LocalDateTime parsedAt,
        ResumeDiagnosisView latestDiagnosis,
        boolean canEdit,
        String downloadUrl,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}