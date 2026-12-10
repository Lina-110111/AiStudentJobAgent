package com.campus.jobagent.modules.user.vo;

import java.util.List;

public record UserDataScopeView(
        Long studentClassId,
        Long studentCollegeId,
        List<Long> managedClassIds,
        List<Long> managedCollegeIds,
        List<Long> companyIds
) {

    public UserDataScopeView {
        managedClassIds = managedClassIds == null ? List.of() : List.copyOf(managedClassIds);
        managedCollegeIds =
                managedCollegeIds == null ? List.of() : List.copyOf(managedCollegeIds);
        companyIds = companyIds == null ? List.of() : List.copyOf(companyIds);
    }
}
