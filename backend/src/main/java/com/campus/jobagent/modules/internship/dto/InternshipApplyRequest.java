package com.campus.jobagent.modules.internship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * 提交或修改实习申请的请求体。
 */
public record InternshipApplyRequest(
        @NotBlank(message = "实习单位不能为空")
        @Size(max = 200, message = "实习单位不能超过 200 字")
        String companyName,

        @NotBlank(message = "实习岗位不能为空")
        @Size(max = 150, message = "实习岗位不能超过 150 字")
        String positionName,

        @Size(max = 50, message = "企业导师姓名不能超过 50 字")
        String mentorName,

        Long mentorId,

        Long counselorId,

        @NotNull(message = "实习开始日期不能为空")
        LocalDate startDate,

        @NotNull(message = "实习结束日期不能为空")
        LocalDate endDate,

        @Size(max = 2000, message = "实习内容不能超过 2000 字")
        String description
) {
}
