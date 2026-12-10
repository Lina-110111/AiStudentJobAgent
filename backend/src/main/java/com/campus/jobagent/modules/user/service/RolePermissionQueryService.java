package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.vo.PermissionView;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;

import java.util.List;

public interface RolePermissionQueryService {

    List<RoleSummaryView> findRolesByUserId(Long userId);

    List<String> findRoleCodesByUserId(Long userId);

    List<String> findPermissionCodesByUserId(Long userId);

    List<PermissionView> findPermissionsByUserId(Long userId);

    List<String> findPermissionCodesByRoleId(Long roleId);
}
