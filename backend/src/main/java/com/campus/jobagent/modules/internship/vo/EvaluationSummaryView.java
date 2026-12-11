package com.campus.jobagent.modules.internship.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 三方评价汇总。未三方齐全时 weightedScore 为 null，界面展示“待评价（x/3）”。
 */
public record EvaluationSummaryView(
        List<EvaluationItemView> evaluations,
        Map<String, BigDecimal> weights,
        BigDecimal weightedScore,
        boolean completed,
        long evaluatedCount
) {
}
