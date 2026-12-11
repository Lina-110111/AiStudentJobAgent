package com.campus.jobagent.modules.policy.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record PolicyPageQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 100, message = "size 不能超过 100")
        Integer size,

        @Size(max = 60, message = "关键词长度不能超过 60 个字符")
        String keyword,

        @Min(value = 1, message = "分类 ID 不正确")
        Long categoryId,

        @Size(max = 20, message = "政策状态不正确")
        String status
) {
}
