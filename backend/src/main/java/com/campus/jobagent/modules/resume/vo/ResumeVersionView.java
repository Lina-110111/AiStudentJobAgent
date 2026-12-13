package com.campus.jobagent.modules.resume.vo;

import java.time.LocalDateTime;

/**
 * 简历历史版本列表项。
 */
public record ResumeVersionView(
        Integer versionNo,
        String templateCode,
        LocalDateTime createdAt
) {
}