package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.dto.ChangePasswordCommand;
import com.campus.jobagent.modules.auth.dto.LoginCommand;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.LoginFailureReason;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.AuthCredentials;
import com.campus.jobagent.modules.auth.vo.LoginResultView;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.security.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 认证核心服务：登录、退出登录、修改密码。
 *
 * <p>登录按固定顺序经过七道检查，任何一步失败都会记录失败日志：</p>
 * <ol>
 *   <li>图形验证码（一次性消费，防脚本重放）；</li>
 *   <li>登录限流/锁定（按账号 + IP 控制尝试频率）；</li>
 *   <li>账号是否存在；</li>
 *   <li>账号是否被禁用；</li>
 *   <li>是否分配了角色；</li>
 *   <li>学生账号是否完成邮箱验证；</li>
 *   <li>BCrypt 密码比对。</li>
 * </ol>
 *
 * <p>全部通过后才会签发带 jti 的 JWT 并创建 TokenSession，两者共同构成登录态。</p>
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final CaptchaService captchaService;
    private final AuthCredentialService credentialService;
    private final PasswordService passwordService;
    private final RolePermissionQueryService rolePermissionQueryService;
    private final LoginAttemptService loginAttemptService;
    private final AuthLoginLogService loginLogService;
    private final JwtTokenProvider jwtTokenProvider;
    private final HmacSha256Service hmacSha256Service;
    private final LoginSuccessService loginSuccessService;
    private final TokenSessionService tokenSessionService;
    private final SysUserMapper userMapper;
    private final Clock clock;

    public AuthServiceImpl(
            CaptchaService captchaService,
            AuthCredentialService credentialService,
            PasswordService passwordService,
            RolePermissionQueryService rolePermissionQueryService,
            LoginAttemptService loginAttemptService,
            AuthLoginLogService loginLogService,
            JwtTokenProvider jwtTokenProvider,
            HmacSha256Service hmacSha256Service,
            LoginSuccessService loginSuccessService,
            TokenSessionService tokenSessionService,
            SysUserMapper userMapper,
            @Qualifier("authClock") Clock clock) {
        this.captchaService = captchaService;
        this.credentialService = credentialService;
        this.passwordService = passwordService;
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.loginAttemptService = loginAttemptService;
        this.loginLogService = loginLogService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.hmacSha256Service = hmacSha256Service;
        this.loginSuccessService = loginSuccessService;
        this.tokenSessionService = tokenSessionService;
        this.userMapper = userMapper;
        this.clock = clock;
    }

    /**
     * 登录：完成全部前置校验后签发令牌并建立服务端会话。
     *
     * @param command 登录参数（账号、密码、验证码、客户端 IP 与 User-Agent）
     * @return 访问令牌、有效期及当前用户信息
     * @throws BizException 任一校验失败时抛出；账号与密码问题统一提示「账号或密码错误」
     */
    @Override
    public LoginResultView login(LoginCommand command) {
        validateLoginCommand(command);
        String account = command.account().trim();
        String clientIp = trimToNull(command.clientIp());
        String userAgent = trimToNull(command.userAgent());

        // 第 1 步：图形验证码。验证成功即消费，不能重复使用同一答案重放
        try {
            captchaService.verify(
                    command.captchaChallengeId(),
                    CaptchaScene.LOGIN,
                    command.captchaAnswer());
        } catch (BizException exception) {
            loginLogService.recordFailure(
                    null,
                    account,
                    LoginFailureReason.CAPTCHA_INVALID,
                    clientIp,
                    userAgent);
            throw exception;
        }

        // 第 2 步：登录频率限制。失败次数过多或触发限流时直接拒绝
        try {
            loginAttemptService.assertAllowed(account, clientIp);
        } catch (BizException exception) {
            loginLogService.recordFailure(
                    null,
                    account,
                    LoginFailureReason.ACCOUNT_LOCKED,
                    clientIp,
                    userAgent);
            throw exception;
        }

        // 第 3 步：账号是否存在。对外提示与密码错误保持一致，防止账号枚举
        Optional<AuthCredentials> credentialsOptional =
                credentialService.findByLoginAccount(account);
        if (credentialsOptional.isEmpty()) {
            failLogin(
                    null,
                    account,
                    LoginFailureReason.INVALID_CREDENTIALS,
                    clientIp,
                    userAgent);
        }

        AuthCredentials credentials = credentialsOptional.orElseThrow();
        // 第 4 步：账号状态，status=1 才允许登录
        if (!Integer.valueOf(1).equals(credentials.status())) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.ACCOUNT_DISABLED,
                    clientIp,
                    userAgent);
        }

        // 第 5 步：必须已分配角色，否则即使登录成功也没有任何权限
        List<String> roles = rolePermissionQueryService
                .findRoleCodesByUserId(credentials.userId())
                .stream()
                .distinct()
                .toList();
        if (roles.isEmpty()) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.ROLE_NOT_ASSIGNED,
                    clientIp,
                    userAgent);
        }
        // 第 6 步：学生账号必须先完成邮箱验证，保证注册邮箱真实可用
        if (roles.contains(RoleCode.STUDENT.name())
                && credentials.emailVerifiedAt() == null) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.EMAIL_NOT_VERIFIED,
                    clientIp,
                    userAgent);
        }

        // 第 7 步：BCrypt 密码比对，原始密码只在内存中参与计算，不落库、不写日志
        if (!passwordService.matches(command.password(), credentials.passwordHash())) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.INVALID_CREDENTIALS,
                    clientIp,
                    userAgent);
        }

        // 全部通过：生成随机 jti，签发 JWT；jti 的摘要随后写入 TokenSession，支持主动撤销
        String jti = UUID.randomUUID().toString();
        String accessToken = jwtTokenProvider.generateTokenWithJti(
                credentials.userId(),
                credentials.username(),
                roles,
                jti);
        Claims claims = jwtTokenProvider.parseClaims(accessToken);
        LocalDateTime issuedAt = LocalDateTime.ofInstant(
                claims.getIssuedAt().toInstant(),
                clock.getZone());
        LocalDateTime expiresAt = LocalDateTime.ofInstant(
                claims.getExpiration().toInstant(),
                clock.getZone());
        long expiresIn = Math.max(
                0,
                Duration.between(issuedAt, expiresAt).toSeconds());

        // 建会话、记成功日志、组装返回结果
        return loginSuccessService.complete(
                credentials,
                roles,
                accessToken,
                hmacSha256Service.hash(jti),
                issuedAt,
                expiresAt,
                expiresIn,
                clientIp,
                userAgent);
    }

    /**
     * 退出登录：撤销当前 jti 对应的服务端会话，令牌立即失效。
     *
     * <p>参数异常时直接返回而不报错，退出操作保证幂等，重复调用结果一致。</p>
     *
     * @param jti       当前令牌的唯一标识
     * @param userId    当前用户 ID，同时作为审计操作人
     * @param clientIp  客户端 IP
     * @param userAgent 客户端标识
     */
    @Override
    @Transactional
    public void logout(String jti, Long userId, String clientIp, String userAgent) {
        if (!StringUtils.hasText(jti)
                || jti.length() > 128
                || userId == null
                || userId <= 0) {
            return;
        }
        tokenSessionService.revokeByJtiHash(
                hmacSha256Service.hash(jti),
                "LOGOUT",
                userId,
                trimToNull(clientIp),
                trimToNull(userAgent));
    }

    /**
     * 修改密码：先验证旧密码，再写入新哈希，最后撤销该用户所有会话。
     *
     * <p>撤销全部会话是安全要求：密码一旦变更，旧令牌（可能已泄露）不能继续使用。</p>
     *
     * @param command 用户 ID、旧密码、新密码及客户端信息
     * @throws BizException 参数不完整、旧密码错误、新旧密码相同或更新失败时抛出
     */
    @Override
    @Transactional
    public void changePassword(ChangePasswordCommand command) {
        if (command == null
                || command.userId() == null
                || command.userId() <= 0
                || !StringUtils.hasText(command.oldPassword())
                || !StringUtils.hasText(command.newPassword())) {
            throw new BizException(ResultCode.PARAM_INVALID, "密码修改参数不完整");
        }

        AuthCredentials credentials = credentialService.findById(command.userId())
                .orElseThrow(() -> new BizException(
                        ResultCode.UNAUTHORIZED,
                        "用户不存在或登录状态无效"));
        // 改密必须提供正确旧密码，防止他人趁用户离开座位直接改密
        if (!passwordService.matches(command.oldPassword(), credentials.passwordHash())) {
            throw new BizException(ResultCode.UNAUTHORIZED, "旧密码错误");
        }
        // 新旧密码相同没有意义，直接拒绝；matches 再兜一层，防止不同写法绕过等值比较
        if (command.oldPassword().equals(command.newPassword())
                || passwordService.matches(
                        command.newPassword(), credentials.passwordHash())) {
            throw new BizException(ResultCode.PARAM_INVALID, "新密码不能与旧密码相同");
        }

        String newHash;
        try {
            // 重新生成随机盐并计算 BCrypt 哈希，存库的只有哈希
            newHash = passwordService.encode(command.newPassword());
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, exception.getMessage());
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        int updated = userMapper.updatePassword(command.userId(), newHash, now);
        if (updated != 1) {
            throw new BizException(ResultCode.CONFLICT, "密码更新失败，请稍后重试");
        }
        tokenSessionService.revokeAllByUserId(
                command.userId(),
                "PASSWORD_CHANGED",
                command.userId(),
                trimToNull(command.clientIp()),
                trimToNull(command.userAgent()));
    }

    /**
     * 登录失败的统一出口：累计失败次数 + 写失败日志 + 抛出业务异常。
     *
     * <p>无论账号不存在还是密码错误，对外都只提示「账号或密码错误」，
     * 真实原因只进日志，避免攻击者借此判断账号是否存在。</p>
     *
     * @param userId 能定位到用户时传入，账号不存在时为 null
     * @param reason 失败原因，仅用于日志
     */
    private void failLogin(
            Long userId,
            String account,
            LoginFailureReason reason,
            String clientIp,
            String userAgent) {
        loginAttemptService.recordFailure(account, clientIp);
        loginLogService.recordFailure(
                userId,
                account,
                reason,
                clientIp,
                userAgent);
        throw new BizException(
                ResultCode.UNAUTHORIZED,
                "账号或密码错误");
    }

    /**
     * 登录入参的基础校验：账号、密码、验证码缺一不可，账号长度限制防止异常输入。
     *
     * @param command 登录参数
     * @throws BizException 参数不完整时抛出
     */
    private void validateLoginCommand(LoginCommand command) {
        if (command == null
                || !StringUtils.hasText(command.account())
                || command.account().trim().length() > 100
                || !StringUtils.hasText(command.password())
                || !StringUtils.hasText(command.captchaChallengeId())
                || !StringUtils.hasText(command.captchaAnswer())) {
            throw new BizException(
                    ResultCode.PARAM_INVALID,
                    "账号、密码或验证码不能为空");
        }
    }

    /** 空白字符串统一转为 null，避免向日志和会话表写入无意义的空串 */
    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
