package com.campus.jobagent.modules.job.dto;

import com.campus.jobagent.modules.job.enums.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

/**
 * 申请状态更新请求。
 */
public record ApplicationStatusRequest(
        @NotNull(message = "申请状态不能为空")
        ApplicationStatus status
) {
}
