package com.campus.jobagent.modules.interview.vo;

import java.time.LocalDateTime;

/**
 * 面试训练场次视图。
 */
public record SessionView(
        Long id,
        String sceneType,
        Long jobId,
        String jobName,
        String position,
        String status,
        Integer questionCount,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt
) {
}
