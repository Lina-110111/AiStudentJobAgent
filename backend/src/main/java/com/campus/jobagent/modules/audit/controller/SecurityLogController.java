package com.campus.jobagent.modules.audit.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.SecurityEventQuery;
import com.campus.jobagent.modules.audit.service.SecurityLogQueryService;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.SecuritySummary;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 安全日志接口（成员2：安全日志页面，{@code /admin/auth-logs}）。
 *
 * <p>路径用 {@code /api/v1/auth/logs/*}，与库里已存在的权限行
 * {@code api.auth.login-log.page}（{@code /api/v1/auth/logs/login}）、
 * {@code api.auth.operation-log.page}（{@code /api/v1/auth/logs/operations}）
 * 严格对齐——接口路径落到种子数据声明的位置上，不需要新增权限行、也不用改 SQL。
 *
 * <p>三个接口都只读，且只授给院系管理员（服务层再兜一层角色校验）。
 */
@RestController
@RequestMapping("/api/v1/auth/logs")
public class SecurityLogController {

    private final SecurityLogQueryService securityLogQueryService;

    public SecurityLogController(SecurityLogQueryService securityLogQueryService) {
        this.securityLogQueryService = securityLogQueryService;
    }

    /** 登录审计：登录成功 / 失败明细。 */
    @GetMapping("/login")
    @PreAuthorize("hasAuthority('api.auth.login-log.page')")
    public Result<PageResult<LoginLogRow>> loginAudit(@Valid @ModelAttribute SecurityEventQuery query,
                                                      @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(securityLogQueryService.loginAuditPage(query, principal));
    }

    /** 异常操作：写操作里失败的那部分。 */
    @GetMapping("/operations")
    @PreAuthorize("hasAuthority('api.auth.operation-log.page')")
    public Result<PageResult<OperationLogRow>> failedOperations(@Valid @ModelAttribute SecurityEventQuery query,
                                                                @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(securityLogQueryService.failedOperationPage(query, principal));
    }

    /** 安全概览：今日成败量、失败原因分布、可疑来源 IP。 */
    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('api.auth.login-log.page')")
    public Result<SecuritySummary> summary(@AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(securityLogQueryService.summary(principal));
    }
}
