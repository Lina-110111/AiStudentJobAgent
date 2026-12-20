package com.campus.jobagent.modules.audit.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;

/**
 * 操作日志中心查询服务（成员2：文件安全与日志）。
 */
public interface AuditLogQueryService {

    PageResult<OperationLogRow> page(OperationLogQuery query);

    OperationLogSummary summary();
}
