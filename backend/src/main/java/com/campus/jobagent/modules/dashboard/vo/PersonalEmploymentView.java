package com.campus.jobagent.modules.dashboard.vo;

import java.math.BigDecimal;

/**
 * 个人数据看板中的就业统计部分，口径与就业看板概览保持一致。
 */
public record PersonalEmploymentView(
        long recordCount,
        long employedCount,
        double employmentRate,
        BigDecimal averageSalary,
        String rateDefinition
) {
}
