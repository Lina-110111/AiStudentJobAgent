package com.campus.jobagent.modules.search.vo;

import java.util.List;
import java.util.Map;

/**
 * 政策检索命中：正文不直接返回（可能很长），通过 highlight 返回命中片段。
 */
public record PolicySearchHitView(
        Long id,
        String title,
        String issuingDepartment,
        Long publishDate,
        String sourceUrl,
        String status,
        Long categoryId,
        Long createdAt,
        Double score,
        Map<String, List<String>> highlight
) {
}
