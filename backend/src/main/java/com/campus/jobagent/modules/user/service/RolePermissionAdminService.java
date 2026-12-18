package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.dto.RolePermissionUpdateRequest;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;

public interface RolePermissionAdminService {

    RolePermissionsView replacePermissions(String roleCode, RolePermissionUpdateRequest request,
                                           Long operatorUserId, String ipAddress, String userAgent);

    RolePermissionsView addPermission(String roleCode, String permissionCode, Long operatorUserId,
                                      String ipAddress, String userAgent);

    RolePermissionsView removePermission(String roleCode, String permissionCode, Long operatorUserId,
                                         String ipAddress, String userAgent);
}
