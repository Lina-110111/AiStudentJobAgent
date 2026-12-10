package com.campus.jobagent.modules.policy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PolicyQaRequest(
        @NotBlank(message = "问题不能为空")
        @Size(max = 500, message = "问题不能超过 500 个字符")
        String question,

        @Size(max = 36, message = "会话 ID 不正确")
        String conversationId
) {
}
