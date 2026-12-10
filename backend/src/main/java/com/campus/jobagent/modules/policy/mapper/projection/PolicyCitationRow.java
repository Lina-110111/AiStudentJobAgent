package com.campus.jobagent.modules.policy.mapper.projection;

import java.time.LocalDate;

public class PolicyCitationRow {

    private Long qaRecordId;

    private Long policyId;

    private Long chunkId;

    private Integer chunkNo;

    private Integer citationOrder;

    private String title;

    private String issuingDepartment;

    private LocalDate publishDate;

    private String sourceUrl;

    private String content;

    public Long getQaRecordId() {
        return qaRecordId;
    }

    public void setQaRecordId(Long qaRecordId) {
        this.qaRecordId = qaRecordId;
    }

    public Long getPolicyId() {
        return policyId;
    }

    public void setPolicyId(Long policyId) {
        this.policyId = policyId;
    }

    public Long getChunkId() {
        return chunkId;
    }

    public void setChunkId(Long chunkId) {
        this.chunkId = chunkId;
    }

    public Integer getChunkNo() {
        return chunkNo;
    }

    public void setChunkNo(Integer chunkNo) {
        this.chunkNo = chunkNo;
    }

    public Integer getCitationOrder() {
        return citationOrder;
    }

    public void setCitationOrder(Integer citationOrder) {
        this.citationOrder = citationOrder;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getIssuingDepartment() {
        return issuingDepartment;
    }

    public void setIssuingDepartment(String issuingDepartment) {
        this.issuingDepartment = issuingDepartment;
    }

    public LocalDate getPublishDate() {
        return publishDate;
    }

    public void setPublishDate(LocalDate publishDate) {
        this.publishDate = publishDate;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
