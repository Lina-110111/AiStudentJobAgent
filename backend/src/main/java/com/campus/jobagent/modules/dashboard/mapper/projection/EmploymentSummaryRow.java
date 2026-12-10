package com.campus.jobagent.modules.dashboard.mapper.projection;

import java.math.BigDecimal;

public class EmploymentSummaryRow {

    private Long total;

    private Long employedCount;

    private Long furtherStudyCount;

    private Long flexibleCount;

    private Long entrepreneurCount;

    private Long unemployedCount;

    private Long verifiedCount;

    private BigDecimal averageSalary;

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public Long getEmployedCount() {
        return employedCount;
    }

    public void setEmployedCount(Long employedCount) {
        this.employedCount = employedCount;
    }

    public Long getFurtherStudyCount() {
        return furtherStudyCount;
    }

    public void setFurtherStudyCount(Long furtherStudyCount) {
        this.furtherStudyCount = furtherStudyCount;
    }

    public Long getFlexibleCount() {
        return flexibleCount;
    }

    public void setFlexibleCount(Long flexibleCount) {
        this.flexibleCount = flexibleCount;
    }

    public Long getEntrepreneurCount() {
        return entrepreneurCount;
    }

    public void setEntrepreneurCount(Long entrepreneurCount) {
        this.entrepreneurCount = entrepreneurCount;
    }

    public Long getUnemployedCount() {
        return unemployedCount;
    }

    public void setUnemployedCount(Long unemployedCount) {
        this.unemployedCount = unemployedCount;
    }

    public Long getVerifiedCount() {
        return verifiedCount;
    }

    public void setVerifiedCount(Long verifiedCount) {
        this.verifiedCount = verifiedCount;
    }

    public BigDecimal getAverageSalary() {
        return averageSalary;
    }

    public void setAverageSalary(BigDecimal averageSalary) {
        this.averageSalary = averageSalary;
    }
}
