package com.campus.jobagent.modules.resume.dto;

import jakarta.validation.constraints.Size;

/**
 * 简历诊断请求。targetPosition 为空时使用简历中的求职意向。
 */
public record DiagnoseRequest(
        @Size(max = 100, message = "目标岗位不能超过 100 个字符")
        String targetPosition
) {
}