package com.campus.jobagent.modules.audit.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.service.AuditLogQueryService;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志中心接口（成员2：文件安全与日志）。
 *
 * <p>面向"用户与权限 → 操作日志"页面：分页查询 + 顶部统计。
 * 只读接口，不提供删除/编辑，日志一经写入不可篡改。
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
    public Result<PageResult<OperationLogRow>> page(@Valid @ModelAttribute OperationLogQuery query) {
        return Result.ok(auditLogQueryService.page(query));
    }

    @GetMapping("/operation-logs/summary")
    @PreAuthorize("hasAuthority('api.audit.operation-log.page')")
    public Result<OperationLogSummary> summary() {
        return Result.ok(auditLogQueryService.summary());
    }
}
