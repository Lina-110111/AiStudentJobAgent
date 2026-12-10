package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.vo.RolePermissionsView;

public interface RolePermissionReadService {

    RolePermissionsView findByRoleCode(String roleCode);
}
