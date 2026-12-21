package com.campus.jobagent.modules.audit.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.SecurityEventQuery;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.SecuritySummary;
import com.campus.jobagent.security.JwtPrincipal;

/**
 * 安全日志查询（成员2：安全日志页面）。
 *
 * <p>面向"用户与权限 → 安全日志"（{@code /admin/auth-logs}）页面：
 * 登录审计、异常操作、安全概览三个只读视图。
 * 只对院系管理员开放，接口权限沿用库里已存在的
 * {@code api.auth.login-log.page} 与 {@code api.auth.operation-log.page}。
 */
public interface SecurityLogQueryService {

    /** 登录审计分页：登录成功 / 失败（含失败原因、IP、设备）。 */
    PageResult<LoginLogRow> loginAuditPage(SecurityEventQuery query, JwtPrincipal principal);

    /** 异常操作分页：写操作里失败的那部分。 */
    PageResult<OperationLogRow> failedOperationPage(SecurityEventQuery query, JwtPrincipal principal);

    /** 安全概览：今日成败量、失败原因分布、可疑来源 IP。 */
    SecuritySummary summary(JwtPrincipal principal);
}
