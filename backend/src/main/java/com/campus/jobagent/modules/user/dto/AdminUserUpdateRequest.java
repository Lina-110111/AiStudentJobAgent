package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AdminUserUpdateRequest(
        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名不能超过 50 个字符")
        String realName,

        @Size(max = 20, message = "手机号不能超过 20 个字符")
        String phone,

        @Size(max = 50, message = "学号不能超过 50 个字符")
        String studentNo,

        @Positive(message = "班级 ID 必须为正数")
        Long classId,

        @Size(max = 50, message = "学历不能超过 50 个字符")
        String education,

        @Min(value = 2000, message = "毕业年份不正确")
        @Max(value = 2100, message = "毕业年份不正确")
        Integer graduationYear,

        @Size(max = 5000, message = "技能说明不能超过 5000 个字符")
        String skills,

        @Size(max = 5000, message = "求职意向不能超过 5000 个字符")
        String jobIntention
) {
}
