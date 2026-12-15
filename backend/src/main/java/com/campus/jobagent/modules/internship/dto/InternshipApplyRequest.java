package com.campus.jobagent.modules.internship.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * 提交或修改实习申请的请求体。
 * 企业、岗位由服务端校验并生成名称快照；导师、辅导员由服务端推导，不接受学生指定。
 */
public record InternshipApplyRequest(
        Long companyId,

        Long jobId,

        @Size(max = 150, message = "实习岗位不能超过 150 字")
        String positionName,

        @Size(max = 50, message = "企业导师姓名不能超过 50 字")
        String mentorName,

        LocalDate startDate,

        LocalDate endDate,

        @Size(max = 2000, message = "实习内容不能超过 2000 字")
        String description
) {
}
