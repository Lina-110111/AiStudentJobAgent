package com.campus.jobagent.modules.dashboard.mapper.projection;

public class SalaryRangeRow {

    private String rangeLabel;

    private Long total;

    public String getRangeLabel() {
        return rangeLabel;
    }

    public void setRangeLabel(String rangeLabel) {
        this.rangeLabel = rangeLabel;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
