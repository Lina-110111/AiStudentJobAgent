package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record UserDataScopeUpdateRequest(
        @NotNull(message = "管理班级列表不能为空")
        List<@Positive(message = "班级 ID 必须为正数") Long> managedClassIds,

        @NotNull(message = "授权院系列表不能为空")
        List<@Positive(message = "院系 ID 必须为正数") Long> managedCollegeIds,

        @NotNull(message = "所属企业列表不能为空")
        List<@Positive(message = "企业 ID 必须为正数") Long> companyIds
) {
}
