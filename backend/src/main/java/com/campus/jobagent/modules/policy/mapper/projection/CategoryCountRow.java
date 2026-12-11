package com.campus.jobagent.modules.policy.mapper.projection;

public class CategoryCountRow {

    private Long categoryId;

    private Long total;

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
