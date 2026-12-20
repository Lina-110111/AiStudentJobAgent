package com.campus.jobagent.security;

import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.auth.vo.TokenSessionView;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * REST 与 WebSocket 共用的登录会话权威校验。
 *
 * <p>每一次校验都会读取持久化 TokenSession、用户启用状态以及当前角色权限。这里不使用
 * 会延迟感知注销或禁用的长期缓存。</p>
 */
@Component
public class LoginSessionValidator {

    private final TokenSessionService tokenSessionService;
    private final UserQueryService userQueryService;
    private final RolePermissionQueryService rolePermissionQueryService;

    public LoginSessionValidator(
            TokenSessionService tokenSessionService,
            UserQueryService userQueryService,
            RolePermissionQueryService rolePermissionQueryService) {
        this.tokenSessionService = tokenSessionService;
        this.userQueryService = userQueryService;
        this.rolePermissionQueryService = rolePermissionQueryService;
    }

    public Optional<AuthenticatedLoginSession> validate(Long expectedUserId, String jtiHash) {
        if (expectedUserId == null || expectedUserId <= 0) {
            return Optional.empty();
        }

        TokenSessionView session = tokenSessionService.findActiveByJtiHash(jtiHash)
                .filter(active -> expectedUserId.equals(active.userId()))
                .orElse(null);
        if (session == null) {
            return Optional.empty();
        }

        UserAccountView user = userQueryService.findById(expectedUserId)
                .filter(account -> Integer.valueOf(1).equals(account.status()))
                .orElse(null);
        if (user == null) {
            return Optional.empty();
        }

        List<String> roles = rolePermissionQueryService.findRoleCodesByUserId(user.userId());
        if (roles == null || roles.isEmpty()) {
            return Optional.empty();
        }
        List<String> permissions =
                rolePermissionQueryService.findPermissionCodesByUserId(user.userId());

        return Optional.of(new AuthenticatedLoginSession(
                session.sessionId(),
                user.userId(),
                user.username(),
                jtiHash,
                roles.get(0),
                roles,
                permissions));
    }
}
