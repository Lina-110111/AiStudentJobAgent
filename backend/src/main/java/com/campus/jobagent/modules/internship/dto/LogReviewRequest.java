package com.campus.jobagent.modules.internship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LogReviewRequest(
        @NotBlank(message = "批阅意见不能为空")
        @Size(max = 500, message = "批阅意见不能超过 500 字")
        String reviewComment
) {
}
