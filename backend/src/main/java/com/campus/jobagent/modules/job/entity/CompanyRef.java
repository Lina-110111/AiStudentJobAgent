package com.campus.jobagent.modules.job.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

/**
 * 只读企业引用实体：岗位模块仅查询企业名称与状态，不负责企业维护。
 */
@TableName("company")
public class CompanyRef extends BaseEntity {

    private String companyCode;

    private String companyName;

    private String industry;

    private Integer status;

    public String getCompanyCode() {
        return companyCode;
    }

    public void setCompanyCode(String companyCode) {
        this.companyCode = companyCode;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
