package com.campus.jobagent.modules.policy.dto;

import jakarta.validation.constraints.NotBlank;

public record PolicyStatusRequest(
        @NotBlank(message = "政策状态不能为空")
        String status
) {
}
