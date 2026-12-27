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

/**
 * 角色与权限查询服务：RBAC 中「用户 → 角色 → 权限」的读取入口。
 *
 * <p>登录签发令牌、每次请求的会话校验、前端动态菜单都依赖这里的查询结果；
 * 所有方法只读，并且只返回启用状态的角色与权限。</p>
 */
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

    /**
     * 查询用户拥有的启用角色（含名称）。
     *
     * @param userId 用户 ID
     * @return 角色列表；ID 非法时返回空列表
     */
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

    /**
     * 查询用户的角色编码，用于登录时写入 JWT 和构造安全上下文。
     *
     * @param userId 用户 ID
     * @return 角色编码列表；无角色时为空列表，登录会被拒绝
     */
    @Override
    @Transactional(readOnly = true)
    public List<String> findRoleCodesByUserId(Long userId) {
        if (!validId(userId)) {
            return List.of();
        }
        return List.copyOf(roleMapper.selectRoleCodesByUserId(userId));
    }

    /**
     * 查询用户的权限码：经 sys_user_role → sys_role_permission 关联得到，是接口授权的依据。
     *
     * @param userId 用户 ID
     * @return 权限码列表，例如 internship:approve
     */
    @Override
    @Transactional(readOnly = true)
    public List<String> findPermissionCodesByUserId(Long userId) {
        if (!validId(userId)) {
            return List.of();
        }
        return List.copyOf(permissionMapper.selectPermissionCodesByUserId(userId));
    }

    /**
     * 查询用户权限的完整信息（含类型、路径、父级），供前端生成动态菜单和按钮。
     *
     * @param userId 用户 ID
     * @return 权限视图列表
     */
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

    /**
     * 查询某个角色拥有的权限码，用于角色授权回显。
     *
     * @param roleId 角色 ID
     * @return 该角色的权限码列表
     */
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

    /** 角色实体转视图，只暴露必要字段 */
    private RoleSummaryView toView(SysRole role) {
        return new RoleSummaryView(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName());
    }

    /** ID 合法性检查，非法输入直接返回空结果，避免无意义查询 */
    private boolean validId(Long id) {
        return id != null && id > 0;
    }
}
