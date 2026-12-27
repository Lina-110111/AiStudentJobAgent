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

    /**
     * 校验「这个令牌对应的会话现在是否仍然有效」，是 JWT 之外的第二道关卡。
     *
     * <p>依次检查四件事：</p>
     * <ol>
     *   <li>按 jti 摘要能找到未过期、未撤销的 TokenSession，且会话属于该用户；</li>
     *   <li>用户账号存在且状态为启用（status=1）；</li>
     *   <li>用户至少拥有一个角色；</li>
     *   <li>读取该用户当前的权限码，供后续授权使用。</li>
     * </ol>
     *
     * @param expectedUserId JWT 中声明的用户 ID
     * @param jtiHash        JWT 中 jti 的 HMAC-SHA256 摘要
     * @return 校验通过时返回服务端会话；任一条件不满足返回 Optional.empty()
     */
    public Optional<AuthenticatedLoginSession> validate(Long expectedUserId, String jtiHash) { //鉴权
        if (expectedUserId == null || expectedUserId <= 0) {
            return Optional.empty();
        }

        // 会话必须同时满足「jti 匹配 + 属于该用户」，防止把别人的会话套到自己令牌上
        TokenSessionView session = tokenSessionService.findActiveByJtiHash(jtiHash)
                .filter(active -> expectedUserId.equals(active.userId()))
                .orElse(null);
        if (session == null) {
            return Optional.empty();
        }

        // 即便利器和会话都有效，被停用的账号也会在这里被拦下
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
