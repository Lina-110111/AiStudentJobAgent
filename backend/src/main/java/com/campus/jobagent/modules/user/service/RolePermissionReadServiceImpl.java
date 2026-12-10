package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.user.enums.PermissionType;
import com.campus.jobagent.modules.user.mapper.PermissionReadMapper;
import com.campus.jobagent.modules.user.mapper.RoleReadMapper;
import com.campus.jobagent.modules.user.mapper.projection.PermissionReadRow;
import com.campus.jobagent.modules.user.mapper.projection.RoleAggregateRow;
import com.campus.jobagent.modules.user.vo.RolePermissionItemView;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RolePermissionReadServiceImpl implements RolePermissionReadService {

    private final RoleReadMapper roleReadMapper;
    private final PermissionReadMapper permissionReadMapper;

    public RolePermissionReadServiceImpl(
            RoleReadMapper roleReadMapper,
            PermissionReadMapper permissionReadMapper) {
        this.roleReadMapper = roleReadMapper;
        this.permissionReadMapper = permissionReadMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public RolePermissionsView findByRoleCode(String roleCode) {
        if (!StringUtils.hasText(roleCode) || roleCode.length() > 50) {
            throw new BizException(ResultCode.PARAM_INVALID, "角色编码不正确");
        }
        RoleAggregateRow role = roleReadMapper.selectRoleByCode(roleCode.trim());
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }

        List<RolePermissionItemView> permissions =
                permissionReadMapper.selectByRoleCode(role.getRoleCode()).stream()
                        .sorted(Comparator
                                .comparingInt((PermissionReadRow row) ->
                                        typeOrder(row.getPermissionType()))
                                .thenComparing(row -> row.getSortNo() == null
                                        ? Integer.MAX_VALUE
                                        : row.getSortNo())
                                .thenComparing(PermissionReadRow::getId))
                        .map(this::toItem)
                        .toList();
        Map<String, List<RolePermissionItemView>> grouped = new LinkedHashMap<>();
        for (PermissionType type : PermissionType.values()) {
            grouped.put(type.name(), new ArrayList<>());
        }
        permissions.forEach(permission ->
                grouped.computeIfAbsent(
                                permission.permissionType(),
                                ignored -> new ArrayList<>())
                        .add(permission));
        return new RolePermissionsView(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName(),
                permissions,
                grouped);
    }

    private RolePermissionItemView toItem(PermissionReadRow row) {
        return new RolePermissionItemView(
                row.getId(),
                row.getPermissionCode(),
                row.getPermissionName(),
                row.getPermissionType(),
                row.getParentId(),
                row.getResourcePath(),
                row.getHttpMethod(),
                row.getSortNo(),
                row.getStatus());
    }

    private int typeOrder(String permissionType) {
        try {
            return PermissionType.valueOf(permissionType).ordinal();
        } catch (RuntimeException exception) {
            return Integer.MAX_VALUE;
        }
    }
}
