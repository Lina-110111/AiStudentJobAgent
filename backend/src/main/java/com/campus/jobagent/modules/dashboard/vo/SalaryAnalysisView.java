package com.campus.jobagent.modules.dashboard.vo;

import java.math.BigDecimal;
import java.util.List;

public record SalaryAnalysisView(
        BigDecimal averageSalary,
        List<DistributionItemView> salaryRanges,
        List<IndustrySalaryItemView> industrySalaries,
        String dataMode,
        boolean demoData
) {

    public SalaryAnalysisView {
        salaryRanges = salaryRanges == null ? List.of() : List.copyOf(salaryRanges);
        industrySalaries = industrySalaries == null ? List.of() : List.copyOf(industrySalaries);
    }
}
