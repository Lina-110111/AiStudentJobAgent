/*
 * 【AI 面试训练模块】训练场次详情视图
 * 功能：返回场次基本信息与当前状态。
 * 逻辑：创建训练与进入答题页时用于校验场次归属和状态。
 */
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
