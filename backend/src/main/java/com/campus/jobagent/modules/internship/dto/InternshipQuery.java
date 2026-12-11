package com.campus.jobagent.modules.internship.dto;

/**
 * 实习申请分页查询条件。
 */
public class InternshipQuery {

    private long page = 1;

    private long size = 10;

    private String status;

    private String keyword;

    private Boolean onlyMine;

    public long getPage() {
        return page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Boolean getOnlyMine() {
        return onlyMine;
    }

    public void setOnlyMine(Boolean onlyMine) {
        this.onlyMine = onlyMine;
    }
}
