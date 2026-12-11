package com.campus.jobagent.modules.dashboard.vo;

import java.math.BigDecimal;

public record IndustrySalaryItemView(
        String industry,
        BigDecimal averageSalary,
        long total
) {
}
