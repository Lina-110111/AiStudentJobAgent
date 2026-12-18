package com.campus.jobagent.modules.dict.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record DictStatusRequest(
        @NotNull(message = "状态不能为空")
        @Min(value = 0, message = "状态不正确")
        @Max(value = 1, message = "状态不正确")
        Integer status
) {
}
