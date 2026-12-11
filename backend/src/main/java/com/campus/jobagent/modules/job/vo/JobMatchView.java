package com.campus.jobagent.modules.job.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 岗位匹配结果。分数为系统辅助参考，不代表企业最终录用决定。
 */
public record JobMatchView(
        Long jobId,
        String jobName,
        String companyName,
        BigDecimal matchScore,
        String skillMatch,
        String educationMatch,
        String intentionMatch,
        List<String> matchReasons,
        List<String> improvementSuggestions,
        String sourceType,
        String modelName,
        LocalDateTime createdAt,
        String disclaimer
) {
}
