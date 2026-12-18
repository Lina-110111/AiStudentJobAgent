package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record NonStudentUserRequest(
        @NotBlank(message = "用户名不能为空")
        @Pattern(
                regexp = "^[A-Za-z0-9_]{4,50}$",
                message = "用户名需为 4-50 位字母、数字或下划线")
        String username,

        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名不能超过 50 个字符")
        String realName,

        @Size(max = 20, message = "手机号不能超过 20 个字符")
        String phone,

        @Email(message = "邮箱格式不正确")
        @Size(max = 100, message = "邮箱不能超过 100 个字符")
        String email,

        @NotEmpty(message = "至少分配一个非学生角色")
        @Size(max = 3, message = "非学生角色最多选择三个")
        List<@NotBlank(message = "角色编码不能为空") String> roleCodes
) {
}
