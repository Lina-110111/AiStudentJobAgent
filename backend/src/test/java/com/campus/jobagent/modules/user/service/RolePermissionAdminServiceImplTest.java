package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.user.dto.RolePermissionUpdateRequest;
import com.campus.jobagent.modules.user.entity.SysPermission;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysRolePermission;
import com.campus.jobagent.modules.user.mapper.SysPermissionMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysRolePermissionMapper;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolePermissionAdminServiceImplTest {

    @Mock private SysRoleMapper roleMapper;
    @Mock private SysPermissionMapper permissionMapper;
    @Mock private SysRolePermissionMapper rolePermissionMapper;
    @Mock private RolePermissionReadService readService;
    @Mock private RolePermissionQueryService queryService;
    @Mock private AuthAuditService auditService;

    private RolePermissionAdminServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RolePermissionAdminServiceImpl(
                roleMapper, permissionMapper, rolePermissionMapper,
                readService, queryService, auditService);
    }

    @Test
    void replacePermissionsDeletesOldRowsAndInsertsValidatedSet() {
        SysRole role = role(2L, "COUNSELOR");
        SysPermission one = permission(10L, "api.user.page", "API");
        SysPermission two = permission(11L, "page.user.management", "PAGE");
        RolePermissionsView expected = emptyView(role);
        when(roleMapper.findEnabledByRoleCode("COUNSELOR")).thenReturn(role);
        when(permissionMapper.selectBatchIds(any())).thenReturn(List.of(one, two));
        when(readService.findByRoleCode("COUNSELOR")).thenReturn(expected);

        RolePermissionsView actual = service.replacePermissions(
                "COUNSELOR", new RolePermissionUpdateRequest(List.of(10L, 11L)),
                1L, "127.0.0.1", "test");

        assertSame(expected, actual);
        verify(rolePermissionMapper).delete(any());
        verify(rolePermissionMapper, times(2)).insert(any(SysRolePermission.class));
        verify(auditService).record(
                eq(1L), eq("ROLE_PERMISSIONS_REPLACED"), eq("ROLE"), eq(2L),
                any(Map.class), eq("127.0.0.1"), eq("test"));
    }

    @Test
    void collegeAdminCannotLoseRoleManagementEntry() {
        SysRole role = role(4L, "COLLEGE_ADMIN");
        when(roleMapper.findEnabledByRoleCode("COLLEGE_ADMIN")).thenReturn(role);
        when(permissionMapper.selectBatchIds(any()))
                .thenReturn(List.of(permission(10L, "api.user.page", "API")));

        assertThrows(BizException.class, () -> service.replacePermissions(
                "COLLEGE_ADMIN", new RolePermissionUpdateRequest(List.of(10L)),
                1L, "127.0.0.1", "test"));
        verify(rolePermissionMapper, never()).delete(any());
    }

    @Test
    void removingCriticalPermissionIsRejected() {
        SysRole role = role(4L, "COLLEGE_ADMIN");
        when(roleMapper.findEnabledByRoleCode("COLLEGE_ADMIN")).thenReturn(role);
        when(permissionMapper.selectOne(any())).thenReturn(
                permission(20L, "page.role.management", "PAGE"));
        when(queryService.findPermissionCodesByRoleId(4L))
                .thenReturn(List.of("page.role.management", "api.role.permission.update"));

        assertThrows(BizException.class, () -> service.removePermission(
                "COLLEGE_ADMIN", "page.role.management", 1L, "127.0.0.1", "test"));
        verify(rolePermissionMapper, never()).delete(any());
    }

    private SysRole role(Long id, String code) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleCode(code);
        role.setRoleName(code);
        role.setStatus(1);
        return role;
    }

    private SysPermission permission(Long id, String code, String type) {
        SysPermission permission = new SysPermission();
        permission.setId(id);
        permission.setPermissionCode(code);
        permission.setPermissionName(code);
        permission.setPermissionType(type);
        permission.setStatus(1);
        return permission;
    }

    private RolePermissionsView emptyView(SysRole role) {
        return new RolePermissionsView(
                role.getId(), role.getRoleCode(), role.getRoleName(), List.of(), Map.of());
    }
}
