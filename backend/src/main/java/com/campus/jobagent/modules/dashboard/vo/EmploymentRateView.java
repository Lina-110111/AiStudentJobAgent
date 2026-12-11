package com.campus.jobagent.modules.dashboard.vo;

import java.util.List;

public record EmploymentRateView(
        long totalRecords,
        long employmentTotal,
        double employmentRate,
        String rateDefinition,
        List<DistributionItemView> distribution,
        String dataMode,
        boolean demoData
) {

    public EmploymentRateView {
        distribution = distribution == null ? List.of() : List.copyOf(distribution);
    }
}
