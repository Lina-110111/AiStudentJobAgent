package com.campus.jobagent.modules.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.user.dto.RolePermissionUpdateRequest;
import com.campus.jobagent.modules.user.entity.SysPermission;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysRolePermission;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.SysPermissionMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysRolePermissionMapper;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RolePermissionAdminServiceImpl implements RolePermissionAdminService {

    private static final Set<String> COLLEGE_ADMIN_REQUIRED = Set.of(
            "page.role.management", "api.role.permission.update");

    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final RolePermissionReadService readService;
    private final RolePermissionQueryService queryService;
    private final AuthAuditService auditService;

    public RolePermissionAdminServiceImpl(
            SysRoleMapper roleMapper,
            SysPermissionMapper permissionMapper,
            SysRolePermissionMapper rolePermissionMapper,
            RolePermissionReadService readService,
            RolePermissionQueryService queryService,
            AuthAuditService auditService) {
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.readService = readService;
        this.queryService = queryService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public RolePermissionsView replacePermissions(
            String roleCode,
            RolePermissionUpdateRequest request,
            Long operatorUserId,
            String ipAddress,
            String userAgent) {
        SysRole role = requireRole(roleCode);
        Set<Long> permissionIds = validateIds(request.permissionIds());
        List<SysPermission> permissions = permissionIds.isEmpty()
                ? List.of()
                : permissionMapper.selectBatchIds(permissionIds).stream()
                        .filter(item -> Integer.valueOf(1).equals(item.getStatus()))
                        .toList();
        if (permissions.size() != permissionIds.size()) {
            throw new BizException(ResultCode.PARAM_INVALID, "包含不存在或已停用的权限");
        }
        assertCriticalPermissions(role.getRoleCode(),
                permissions.stream().map(SysPermission::getPermissionCode).toList());
        replaceRows(role.getId(), permissions);
        auditService.record(
                operatorUserId, "ROLE_PERMISSIONS_REPLACED", "ROLE", role.getId(),
                Map.of("roleCode", role.getRoleCode(), "permissionIds", permissionIds),
                ipAddress, userAgent);
        return readService.findByRoleCode(role.getRoleCode());
    }

    @Override
    @Transactional
    public RolePermissionsView addPermission(
            String roleCode, String permissionCode, Long operatorUserId,
            String ipAddress, String userAgent) {
        SysRole role = requireRole(roleCode);
        SysPermission permission = requirePermission(permissionCode);
        if (!queryService.findPermissionCodesByRoleId(role.getId())
                .contains(permission.getPermissionCode())) {
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(role.getId());
            relation.setPermissionId(permission.getId());
            rolePermissionMapper.insert(relation);
        }
        auditService.record(
                operatorUserId, "ROLE_PERMISSION_ADDED", "ROLE", role.getId(),
                Map.of("roleCode", role.getRoleCode(),
                        "permissionCode", permission.getPermissionCode()),
                ipAddress, userAgent);
        return readService.findByRoleCode(role.getRoleCode());
    }

    @Override
    @Transactional
    public RolePermissionsView removePermission(
            String roleCode, String permissionCode, Long operatorUserId,
            String ipAddress, String userAgent) {
        SysRole role = requireRole(roleCode);
        SysPermission permission = requirePermission(permissionCode);
        List<String> remaining = queryService.findPermissionCodesByRoleId(role.getId()).stream()
                .filter(code -> !code.equals(permission.getPermissionCode()))
                .toList();
        assertCriticalPermissions(role.getRoleCode(), remaining);
        rolePermissionMapper.delete(Wrappers.<SysRolePermission>lambdaQuery()
                .eq(SysRolePermission::getRoleId, role.getId())
                .eq(SysRolePermission::getPermissionId, permission.getId()));
        auditService.record(
                operatorUserId, "ROLE_PERMISSION_REMOVED", "ROLE", role.getId(),
                Map.of("roleCode", role.getRoleCode(),
                        "permissionCode", permission.getPermissionCode()),
                ipAddress, userAgent);
        return readService.findByRoleCode(role.getRoleCode());
    }

    private void replaceRows(Long roleId, List<SysPermission> permissions) {
        rolePermissionMapper.delete(Wrappers.<SysRolePermission>lambdaQuery()
                .eq(SysRolePermission::getRoleId, roleId));
        for (SysPermission permission : permissions) {
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(roleId);
            relation.setPermissionId(permission.getId());
            rolePermissionMapper.insert(relation);
        }
    }

    private Set<Long> validateIds(List<Long> ids) {
        Set<Long> result = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id == null || id <= 0 || !result.add(id)) {
                throw new BizException(ResultCode.PARAM_INVALID, "权限 ID 列表包含空值、非法值或重复值");
            }
        }
        return result;
    }

    private void assertCriticalPermissions(String roleCode, List<String> codes) {
        if (RoleCode.COLLEGE_ADMIN.name().equals(roleCode)
                && !codes.containsAll(COLLEGE_ADMIN_REQUIRED)) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "院系管理员必须保留角色管理和权限修改能力，避免系统失去授权入口");
        }
    }

    private SysRole requireRole(String roleCode) {
        if (!StringUtils.hasText(roleCode) || roleCode.length() > 50) {
            throw new BizException(ResultCode.PARAM_INVALID, "角色编码不正确");
        }
        SysRole role = roleMapper.findEnabledByRoleCode(roleCode.trim());
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在或已停用");
        }
        return role;
    }

    private SysPermission requirePermission(String permissionCode) {
        if (!StringUtils.hasText(permissionCode) || permissionCode.length() > 100) {
            throw new BizException(ResultCode.PARAM_INVALID, "权限编码不正确");
        }
        SysPermission permission = permissionMapper.selectOne(
                Wrappers.<SysPermission>lambdaQuery()
                        .eq(SysPermission::getPermissionCode, permissionCode.trim())
                        .eq(SysPermission::getStatus, 1)
                        .last("LIMIT 1"));
        if (permission == null) {
            throw new BizException(ResultCode.NOT_FOUND, "权限不存在或已停用");
        }
        return permission;
    }
}
