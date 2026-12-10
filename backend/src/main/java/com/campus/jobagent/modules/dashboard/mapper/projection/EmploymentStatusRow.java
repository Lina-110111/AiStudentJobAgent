package com.campus.jobagent.modules.dashboard.mapper.projection;

public class EmploymentStatusRow {

    private String employmentStatus;

    private Long total;

    public String getEmploymentStatus() {
        return employmentStatus;
    }

    public void setEmploymentStatus(String employmentStatus) {
        this.employmentStatus = employmentStatus;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
