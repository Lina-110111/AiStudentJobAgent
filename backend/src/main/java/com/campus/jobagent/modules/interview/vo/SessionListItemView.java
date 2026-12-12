package com.campus.jobagent.modules.interview.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面试训练历史列表项。
 */
public record SessionListItemView(
        Long id,
        String sceneType,
        String position,
        String status,
        Integer questionCount,
        BigDecimal totalScore,
        LocalDateTime createdAt,
        LocalDateTime finishedAt
) {
}
