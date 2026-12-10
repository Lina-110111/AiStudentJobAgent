package com.campus.jobagent.modules.user.vo;

import java.util.Set;

public record DataScopeSnapshot(
        Long userId,
        Set<String> roleCodes,
        Set<Long> accessibleUserIds,
        Set<Long> managedClassIds,
        Set<Long> managedCollegeIds,
        Set<Long> companyIds
) {

    public DataScopeSnapshot {
        roleCodes = roleCodes == null ? Set.of() : Set.copyOf(roleCodes);
        accessibleUserIds = accessibleUserIds == null
                ? Set.of()
                : Set.copyOf(accessibleUserIds);
        managedClassIds = managedClassIds == null
                ? Set.of()
                : Set.copyOf(managedClassIds);
        managedCollegeIds = managedCollegeIds == null
                ? Set.of()
                : Set.copyOf(managedCollegeIds);
        companyIds = companyIds == null ? Set.of() : Set.copyOf(companyIds);
    }
}
