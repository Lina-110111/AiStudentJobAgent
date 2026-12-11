package com.campus.jobagent.modules.dashboard.mapper.projection;

public class MonthlyCountRow {

    private String monthLabel;

    private Long total;

    public String getMonthLabel() {
        return monthLabel;
    }

    public void setMonthLabel(String monthLabel) {
        this.monthLabel = monthLabel;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
