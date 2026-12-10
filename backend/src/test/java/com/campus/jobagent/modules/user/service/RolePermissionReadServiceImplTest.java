package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.user.mapper.PermissionReadMapper;
import com.campus.jobagent.modules.user.mapper.RoleReadMapper;
import com.campus.jobagent.modules.user.mapper.projection.PermissionReadRow;
import com.campus.jobagent.modules.user.mapper.projection.RoleAggregateRow;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolePermissionReadServiceImplTest {

    @Mock
    private RoleReadMapper roleReadMapper;

    @Mock
    private PermissionReadMapper permissionReadMapper;

    private RolePermissionReadServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RolePermissionReadServiceImpl(
                roleReadMapper,
                permissionReadMapper);
    }

    @Test
    void permissionsAreSortedAndGroupedByType() {
        when(roleReadMapper.selectRoleByCode("STUDENT")).thenReturn(role());
        PermissionReadRow api = permission(
                3L, "api.user.profile.get", "API", 10);
        PermissionReadRow button = permission(
                2L, "button.user.create", "BUTTON", 5);
        PermissionReadRow menu = permission(
                1L, "menu.home", "MENU", 20);
        when(permissionReadMapper.selectByRoleCode("STUDENT"))
                .thenReturn(List.of(api, button, menu));

        RolePermissionsView result = service.findByRoleCode("STUDENT");

        assertEquals(
                List.of("menu.home", "button.user.create", "api.user.profile.get"),
                result.permissions().stream()
                        .map(item -> item.permissionCode())
                        .toList());
        assertEquals(1, result.permissionsByType().get("MENU").size());
        assertEquals(0, result.permissionsByType().get("PAGE").size());
    }

    @Test
    void missingRoleReturnsNotFound() {
        when(roleReadMapper.selectRoleByCode("UNKNOWN")).thenReturn(null);
        assertThrows(BizException.class,
                () -> service.findByRoleCode("UNKNOWN"));
    }

    private RoleAggregateRow role() {
        RoleAggregateRow role = new RoleAggregateRow();
        role.setId(1L);
        role.setRoleCode("STUDENT");
        role.setRoleName("学生");
        return role;
    }

    private PermissionReadRow permission(
            Long id,
            String code,
            String type,
            Integer sortNo) {
        PermissionReadRow row = new PermissionReadRow();
        row.setId(id);
        row.setPermissionCode(code);
        row.setPermissionName(code);
        row.setPermissionType(type);
        row.setSortNo(sortNo);
        row.setStatus(1);
        return row;
    }
}
