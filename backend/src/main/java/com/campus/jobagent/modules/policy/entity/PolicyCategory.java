package com.campus.jobagent.modules.policy.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

@TableName("policy_category")
public class PolicyCategory extends BaseEntity {

    private String categoryName;

    private String description;

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
