package com.campus.jobagent.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        @Pattern(
                regexp = "^[A-Za-z0-9_]{4,50}$",
                message = "用户名需为 4-50 位字母、数字或下划线")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需为 8-72 个字符")
        String password,

        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名不能超过 50 个字符")
        String realName,

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        @Size(max = 100, message = "邮箱不能超过 100 个字符")
        String email,

        @NotBlank(message = "邮箱验证码不能为空")
        @Pattern(regexp = "^\\d{6}$", message = "邮箱验证码必须为 6 位数字")
        String emailCode,

        @NotBlank(message = "验证码挑战 ID 不能为空")
        @Size(max = 36, message = "验证码挑战 ID 长度不正确")
        String captchaChallengeId,

        @NotBlank(message = "验证码答案不能为空")
        @Size(max = 128, message = "验证码答案长度不正确")
        String captchaAnswer,

        @Size(max = 20, message = "手机号不能超过 20 个字符")
        String phone,

        @NotBlank(message = "学号不能为空")
        @Size(max = 50, message = "学号不能超过 50 个字符")
        String studentNo,

        @NotNull(message = "班级不能为空")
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
