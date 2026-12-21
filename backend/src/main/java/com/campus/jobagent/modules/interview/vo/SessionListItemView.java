/*
 * 【AI 面试训练模块】历史列表行视图
 * 功能：返回场次 ID、场景、岗位、状态、题量、平均分与时间。
 * 逻辑：平均分由该场次所有已评分记录汇总计算，未评分时为 null。
 */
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
