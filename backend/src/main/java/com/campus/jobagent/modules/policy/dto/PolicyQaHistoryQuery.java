package com.campus.jobagent.modules.policy.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record PolicyQaHistoryQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 50, message = "size 不能超过 50")
        Integer size,

        @Size(max = 36, message = "会话 ID 不正确")
        String conversationId
) {
}
