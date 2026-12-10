package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;

import java.util.Set;

public interface DataScopeService {

    DataScopeSnapshot resolve(Long userId);

    Set<Long> getAccessibleUserIds(Long userId);

    boolean canAccessUser(Long actorUserId, Long targetUserId);

    boolean canAccessStudent(Long actorUserId, Long targetStudentUserId);

    boolean canAccessCompany(Long actorUserId, Long companyId);

    boolean canAccessCollege(Long actorUserId, Long collegeId);
}
