package com.campus.jobagent.modules.internship.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record EvaluationRequest(
        @NotNull(message = "评分不能为空")
        @DecimalMin(value = "0", message = "评分不能小于 0")
        @DecimalMax(value = "100", message = "评分不能大于 100")
        BigDecimal score,

        @Size(max = 1000, message = "评价内容不能超过 1000 字")
        String comment
) {
}
