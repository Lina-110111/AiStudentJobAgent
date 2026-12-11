package com.campus.jobagent.modules.internship.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

@TableName("workflow_definition")
public class WorkflowDefinition extends BaseEntity {

    private String processCode;

    private String processName;

    private String description;

    private Integer status;

    public String getProcessCode() {
        return processCode;
    }

    public void setProcessCode(String processCode) {
        this.processCode = processCode;
    }

    public String getProcessName() {
        return processName;
    }

    public void setProcessName(String processName) {
        this.processName = processName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
