package com.campus.jobagent.common.page;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record PageQuery(
        @Min(value = 1, message = "page 不能小于 1")
        long page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        long size
) {
}
