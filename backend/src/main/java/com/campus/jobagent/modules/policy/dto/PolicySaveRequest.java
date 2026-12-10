package com.campus.jobagent.modules.policy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PolicySaveRequest(
        @NotNull(message = "请选择政策分类")
        Long categoryId,

        @NotBlank(message = "政策标题不能为空")
        @Size(max = 200, message = "政策标题不能超过 200 个字符")
        String title,

        @Size(max = 100, message = "发布部门不能超过 100 个字符")
        String issuingDepartment,

        LocalDate publishDate,

        @NotBlank(message = "政策正文不能为空")
        @Size(max = 20000, message = "政策正文不能超过 20000 个字符")
        String content,

        @Size(max = 500, message = "来源链接不能超过 500 个字符")
        String sourceUrl,

        @Size(max = 20, message = "政策状态不正确")
        String status
) {
}
