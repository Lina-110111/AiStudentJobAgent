package com.campus.jobagent.modules.internship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record InternshipLogRequest(
        @NotNull(message = "日志日期不能为空")
        LocalDate logDate,

        @NotBlank(message = "日志内容不能为空")
        @Size(max = 3000, message = "日志内容不能超过 3000 字")
        String content
) {
}
