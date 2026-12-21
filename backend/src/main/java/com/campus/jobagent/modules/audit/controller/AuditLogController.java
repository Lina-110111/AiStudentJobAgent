package com.campus.jobagent.modules.audit.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.LoginLogQuery;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.service.AuditLogQueryService;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.LoginLogSummary;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志中心接口（成员2：文件安全与日志）。
 *
 * <p>面向"用户与权限 → 操作日志"（全量）与"我的操作记录"（仅本人）两个页面：
 * 分页查询 + 顶部统计。
 * 只读接口，不提供删除/编辑，日志一经写入不可篡改。
 *
 * <p><b>数据范围</b>：四个角色都能进这两个页面（权限 {@code api.audit.operation-log.page}），
 * 但可见数据由服务层按角色收敛——院系管理员、辅导员看全部；企业 HR、学生只能看到
 * 自己账号产生的日志，前端传的 {@code operatorUserId} 会被忽略。
 * 这样"谁都要能查自己做过什么"，但不会让一个学生翻到别人的操作记录。
 */
@RestController
@RequestMapping("/api/v1/audit")
public class AuditLogController {

    private final AuditLogQueryService auditLogQueryService;

    public AuditLogController(AuditLogQueryService auditLogQueryService) {
        this.auditLogQueryService = auditLogQueryService;
    }

    @GetMapping("/operation-logs")
    @PreAuthorize("hasAuthority('api.audit.operation-log.page')")
    public Result<PageResult<OperationLogRow>> page(@Valid @ModelAttribute OperationLogQuery query,
                                                    @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(auditLogQueryService.page(query, principal));
    }

    @GetMapping("/operation-logs/summary")
    @PreAuthorize("hasAuthority('api.audit.operation-log.page')")
    public Result<OperationLogSummary> summary(@AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(auditLogQueryService.summary(principal));
    }

    /**
     * 登录日志：登录成功 / 失败（含失败原因、IP、UA）分页。
     * 与操作日志同一套数据范围收敛规则，前端"操作日志"页面用 tab 切换。
     */
    @GetMapping("/login-logs")
    @PreAuthorize("hasAuthority('api.audit.login-log.page')")
    public Result<PageResult<LoginLogRow>> loginPage(@Valid @ModelAttribute LoginLogQuery query,
                                                     @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(auditLogQueryService.loginPage(query, principal));
    }

    @GetMapping("/login-logs/summary")
    @PreAuthorize("hasAuthority('api.audit.login-log.page')")
    public Result<LoginLogSummary> loginSummary(@AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(auditLogQueryService.loginSummary(principal));
    }
}
