package com.campus.jobagent.modules.job.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 岗位新增与修改请求。
 */
public record JobPostRequest(
        Long companyId,

        @NotBlank(message = "岗位名称不能为空")
        @Size(max = 150, message = "岗位名称不能超过 150 个字符")
        String jobName,

        @Size(max = 50, message = "岗位类型不能超过 50 个字符")
        String jobType,

        @Size(max = 50, message = "工作城市不能超过 50 个字符")
        String city,

        @Size(max = 50, message = "学历要求不能超过 50 个字符")
        String educationRequirement,

        @DecimalMin(value = "0", message = "薪资下限不能为负数")
        BigDecimal salaryMin,

        @DecimalMin(value = "0", message = "薪资上限不能为负数")
        BigDecimal salaryMax,

        String jobDescription,

        String requirements,

        LocalDateTime deadline,

        String status
) {
}
