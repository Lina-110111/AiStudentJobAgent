package com.campus.jobagent.modules.job.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 岗位匹配结果。分数为系统辅助参考，不代表企业最终录用决定。
 *
 * <p>resumeId / resumeTitle / resumeVersionId / resumeVersionNo 记录本次匹配使用的简历与版本；
 * 未选择简历、仅使用学生档案时四者为空。</p>
 */
public record JobMatchView(
        Long jobId,
        String jobName,
        String companyName,
        Long resumeId,
        String resumeTitle,
        Long resumeVersionId,
        Integer resumeVersionNo,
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
