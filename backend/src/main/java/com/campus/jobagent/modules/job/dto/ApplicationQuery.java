package com.campus.jobagent.modules.job.dto;

/**
 * 申请记录查询参数。
 */
public class ApplicationQuery {

    private String status;

    private Long jobId;

    private long page = 1;

    private long size = 10;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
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
