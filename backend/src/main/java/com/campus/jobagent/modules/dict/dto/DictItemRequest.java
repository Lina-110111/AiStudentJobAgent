package com.campus.jobagent.modules.dict.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DictItemRequest(
        @NotBlank(message = "字典值不能为空")
        @Size(max = 100, message = "字典值不能超过 100 个字符")
        String itemValue,

        @NotBlank(message = "字典显示文本不能为空")
        @Size(max = 100, message = "字典显示文本不能超过 100 个字符")
        String itemLabel,

        @Min(value = 0, message = "排序值不能小于 0")
        @Max(value = 99999, message = "排序值不能超过 99999")
        Integer sortNo,

        @Min(value = 0, message = "状态不正确")
        @Max(value = 1, message = "状态不正确")
        Integer status,

        @Size(max = 255, message = "备注不能超过 255 个字符")
        String remark
) {
}
