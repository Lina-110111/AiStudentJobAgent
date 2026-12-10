package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.entity.SysPermission;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.mapper.SysPermissionMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.vo.PermissionView;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolePermissionQueryServiceImplTest {

    @Mock
    private SysRoleMapper roleMapper;

    @Mock
    private SysPermissionMapper permissionMapper;

    private RolePermissionQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RolePermissionQueryServiceImpl(roleMapper, permissionMapper);
    }

    @Test
    void returnsRolesAndPermissionsForUser() {
        SysRole role = new SysRole();
        role.setId(1L);
        role.setRoleCode("STUDENT");
        role.setRoleName("学生");
        when(roleMapper.selectEnabledByUserId(9L)).thenReturn(List.of(role));
        when(permissionMapper.selectPermissionCodesByUserId(9L))
                .thenReturn(List.of("page.home", "data.self"));

        List<RoleSummaryView> roles = service.findRolesByUserId(9L);
        List<String> permissions = service.findPermissionCodesByUserId(9L);

        assertEquals("STUDENT", roles.get(0).roleCode());
        assertEquals(List.of("page.home", "data.self"), permissions);
    }

    @Test
    void returnsPermissionCodesForRole() {
        SysPermission permission = new SysPermission();
        permission.setPermissionCode("api.user.page");
        when(permissionMapper.selectEnabledByRoleId(4L))
                .thenReturn(List.of(permission));

        assertEquals(List.of("api.user.page"),
                service.findPermissionCodesByRoleId(4L));
    }

    @Test
    void returnsPermissionDetailsWithType() {
        SysPermission permission = new SysPermission();
        permission.setPermissionCode("api.user.create");
        permission.setPermissionName("邀请创建用户");
        permission.setPermissionType("API");
        permission.setResourcePath("/api/v1/users");
        permission.setSortNo(50);
        when(permissionMapper.selectEnabledByUserId(9L))
                .thenReturn(List.of(permission));

        List<PermissionView> permissions = service.findPermissionsByUserId(9L);

        assertEquals("API", permissions.get(0).permissionType());
        assertEquals("/api/v1/users", permissions.get(0).resourcePath());
    }
}
