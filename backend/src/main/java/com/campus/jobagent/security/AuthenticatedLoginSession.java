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

    public AuthenticatedLoginSession {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
    }

    public boolean hasPermission(String permission) {
        return StringUtils.hasText(permission) && permissions.contains(permission);
    }

    /** 返回数据库中的当前角色和权限，不采用访问令牌内可能过期的声明。 */
    public Set<String> authorityValues() {
        Set<String> authorities = new LinkedHashSet<>();
        roleCodes.stream()
                .filter(StringUtils::hasText)
                .map(role -> "ROLE_" + role)
                .forEach(authorities::add);
        permissions.stream()
                .filter(StringUtils::hasText)
                .forEach(authorities::add);
        return authorities;
    }
}
