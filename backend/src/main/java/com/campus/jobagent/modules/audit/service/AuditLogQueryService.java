package com.campus.jobagent.modules.audit.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.LoginLogQuery;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.LoginLogSummary;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
import com.campus.jobagent.security.JwtPrincipal;

/**
 * 操作日志中心查询服务（成员2：文件安全与日志）。
 *
 * <p>两个方法都要求传入当前登录用户：可见数据范围由服务层按角色收敛，
 * 不信任前端传入的操作人条件。
 */
public interface AuditLogQueryService {

    PageResult<OperationLogRow> page(OperationLogQuery query, JwtPrincipal principal);

    OperationLogSummary summary(JwtPrincipal principal);

    /** 登录日志分页，可见范围与操作日志同一套收敛规则。 */
    PageResult<LoginLogRow> loginPage(LoginLogQuery query, JwtPrincipal principal);

    /** 登录日志顶部统计。 */
    LoginLogSummary loginSummary(JwtPrincipal principal);

    /** 当前登录用户是否拥有全量可见范围（管理员 / 辅导员）。 */
    boolean hasFullScope(JwtPrincipal principal);
}
