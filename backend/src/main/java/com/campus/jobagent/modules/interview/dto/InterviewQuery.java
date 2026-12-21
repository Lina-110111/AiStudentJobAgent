/*
 * 【AI 面试训练模块】面试历史查询条件
 * 功能：接收页码、每页条数、训练状态与场景类型。
 * 逻辑：每页条数在后端被限制在 1~200，状态和场景做枚举校验，非法值返回参数错误。
 */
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
