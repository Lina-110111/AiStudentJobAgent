package com.campus.jobagent.security;

import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 已在数据库中重新校验过的登录会话。
 *
 * <p>该对象只由 {@link LoginSessionValidator} 创建，用作认证上下文中的服务端信息，
 * 不能接收任何客户端提交的用户 ID 或会话标识。</p>
 *
 * @param sessionId   TokenSession 主键，撤销会话时使用
 * @param userId      用户 ID
 * @param username    用户名
 * @param jtiHash     令牌 jti 的摘要，用于定位会话
 * @param roleCode    主角色编码
 * @param roleCodes   全部角色编码
 * @param permissions 当前生效的权限码
 */
public record AuthenticatedLoginSession(
        Long sessionId,
        Long userId,
        String username,
        String jtiHash,
        String roleCode,
        List<String> roleCodes,
        List<String> permissions
) {

    /** 紧凑构造器：对集合做不可变拷贝，防止外部修改导致权限被意外扩大 */
    public AuthenticatedLoginSession {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
    }

    /**
     * 判断当前会话是否拥有某个权限码。
     *
     * @param permission 权限码，例如 internship:approve
     * @return 拥有该权限返回 true
     */
    public boolean hasPermission(String permission) {
        return StringUtils.hasText(permission) && permissions.contains(permission);
    }

    /**
     * 返回数据库中的当前角色和权限，不采用访问令牌内可能过期的声明。
     *
     * @return Spring Security 所需的权限集合：角色会加 ROLE_ 前缀，权限码原样保留
     */
    public Set<String> authorityValues() {
        Set<String> authorities = new LinkedHashSet<>();
        roleCodes.stream()
                .filter(StringUtils::hasText)
                .map(role -> "ROLE_" + role) // Spring Security 约定：角色以 ROLE_ 前缀区分于权限码
                .forEach(authorities::add);
        permissions.stream()
                .filter(StringUtils::hasText)
                .forEach(authorities::add);
        return authorities;
    }
}
