package com.campus.jobagent.modules.job.dto;

/**
 * 岗位列表查询参数。分页缺省值在 getter 中兜底，避免未传参时校验失败。
 */
public class JobQuery {

    private String keyword;

    private String city;

    private String jobType;

    private String status;

    private Boolean mine;

    private long page = 1;

    private long size = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getJobType() {
        return jobType;
    }

    public void setJobType(String jobType) {
        this.jobType = jobType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getMine() {
        return mine;
    }

    public void setMine(Boolean mine) {
        this.mine = mine;
    }

    public long getPage() {
        return page < 1 ? 1 : page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        if (size < 1) {
            return 10;
        }
        return Math.min(size, 200);
    }

    public void setSize(long size) {
        this.size = size;
    }
}
