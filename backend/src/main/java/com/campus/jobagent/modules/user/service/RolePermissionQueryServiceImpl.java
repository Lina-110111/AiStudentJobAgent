package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.entity.SysPermission;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.mapper.SysPermissionMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.vo.PermissionView;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RolePermissionQueryServiceImpl implements RolePermissionQueryService {

    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;

    public RolePermissionQueryServiceImpl(
            SysRoleMapper roleMapper,
            SysPermissionMapper permissionMapper) {
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleSummaryView> findRolesByUserId(Long userId) {
        if (!validId(userId)) {
            return List.of();
        }
        return roleMapper.selectEnabledByUserId(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findRoleCodesByUserId(Long userId) {
        if (!validId(userId)) {
            return List.of();
        }
        return List.copyOf(roleMapper.selectRoleCodesByUserId(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findPermissionCodesByUserId(Long userId) {
        if (!validId(userId)) {
            return List.of();
        }
        return List.copyOf(permissionMapper.selectPermissionCodesByUserId(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionView> findPermissionsByUserId(Long userId) {
        if (!validId(userId)) {
            return List.of();
        }
        return permissionMapper.selectEnabledByUserId(userId).stream()
                .map(permission -> new PermissionView(
                        permission.getId(),
                        permission.getPermissionCode(),
                        permission.getPermissionName(),
                        permission.getPermissionType(),
                        permission.getResourcePath(),
                        permission.getParentId(),
                        permission.getSortNo()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findPermissionCodesByRoleId(Long roleId) {
        if (!validId(roleId)) {
            return List.of();
        }
        return permissionMapper.selectEnabledByRoleId(roleId).stream()
                .map(SysPermission::getPermissionCode)
                .toList();
    }

    private RoleSummaryView toView(SysRole role) {
        return new RoleSummaryView(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName());
    }

    private boolean validId(Long id) {
        return id != null && id > 0;
    }
}
