package com.campus.jobagent.modules.interview.dto;

/**
 * 面试训练历史分页查询条件。
 */
public class InterviewQuery {

    private long page = 1;

    private long size = 10;

    private String status;

    private String sceneType;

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

    public String getSceneType() {
        return sceneType;
    }

    public void setSceneType(String sceneType) {
        this.sceneType = sceneType;
    }
}
