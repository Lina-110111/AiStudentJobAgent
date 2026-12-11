package com.campus.jobagent.modules.internship.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

@TableName("workflow_node")
public class WorkflowNode extends BaseEntity {

    private Long definitionId;

    private String nodeCode;

    private String nodeName;

    private Integer nodeOrder;

    private String approverRole;

    private String prevNodeCode;

    private String nextNodeCode;

    private Integer status;

    public Long getDefinitionId() {
        return definitionId;
    }

    public void setDefinitionId(Long definitionId) {
        this.definitionId = definitionId;
    }

    public String getNodeCode() {
        return nodeCode;
    }

    public void setNodeCode(String nodeCode) {
        this.nodeCode = nodeCode;
    }

    public String getNodeName() {
        return nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public Integer getNodeOrder() {
        return nodeOrder;
    }

    public void setNodeOrder(Integer nodeOrder) {
        this.nodeOrder = nodeOrder;
    }

    public String getApproverRole() {
        return approverRole;
    }

    public void setApproverRole(String approverRole) {
        this.approverRole = approverRole;
    }

    public String getPrevNodeCode() {
        return prevNodeCode;
    }

    public void setPrevNodeCode(String prevNodeCode) {
        this.prevNodeCode = prevNodeCode;
    }

    public String getNextNodeCode() {
        return nextNodeCode;
    }

    public void setNextNodeCode(String nextNodeCode) {
        this.nextNodeCode = nextNodeCode;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
