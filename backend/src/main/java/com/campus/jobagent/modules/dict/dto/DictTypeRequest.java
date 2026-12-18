package com.campus.jobagent.modules.dict.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DictTypeRequest(
        @NotBlank(message = "字典编码不能为空")
        @Pattern(
                regexp = "^[a-z][a-z0-9_.-]{1,99}$",
                message = "字典编码需以小写字母开头，仅包含小写字母、数字、下划线、点或短横线")
        String dictCode,

        @NotBlank(message = "字典名称不能为空")
        @Size(max = 100, message = "字典名称不能超过 100 个字符")
        String dictName,

        @Size(max = 255, message = "字典说明不能超过 255 个字符")
        String description
) {
}
