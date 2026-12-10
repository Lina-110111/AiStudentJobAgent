package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UserLogPageQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        Integer size
) {
}
