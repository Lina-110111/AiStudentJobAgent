package com.campus.jobagent.modules.dashboard.vo;

import java.math.BigDecimal;

public record DashboardOverviewView(
        long totalRecords,
        long employedCount,
        long employmentTotal,
        long furtherStudyCount,
        long flexibleCount,
        long entrepreneurCount,
        long unemployedCount,
        long verifiedCount,
        double employmentRate,
        BigDecimal averageSalary,
        String rateDefinition,
        String scopeDescription,
        String dataMode,
        boolean demoData,
        String notice
) {
}
