package com.campus.jobagent.modules.dashboard.mapper.projection;

import java.math.BigDecimal;

public class IndustryStatRow {

    private String industry;

    private Long total;

    private BigDecimal averageSalary;

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public BigDecimal getAverageSalary() {
        return averageSalary;
    }

    public void setAverageSalary(BigDecimal averageSalary) {
        this.averageSalary = averageSalary;
    }
}
