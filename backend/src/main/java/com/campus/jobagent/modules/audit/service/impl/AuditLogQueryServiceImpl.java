package com.campus.jobagent.modules.audit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.LoginLogQuery;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.mapper.AuditLogQueryMapper;
import com.campus.jobagent.modules.audit.service.AuditLogQueryService;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.LoginLogSummary;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 操作日志中心查询实现（成员2：文件安全与日志）。
 *
 * <p><b>数据范围（服务端强制，不信任前端）</b>：
 * <ul>
 *   <li>{@code COLLEGE_ADMIN}、{@code COUNSELOR}：看全部日志，可按操作人筛选；</li>
 *   <li>{@code HR}、{@code STUDENT}：只看自己账号产生的日志，前端传的
 *       {@code operatorUserId} 被直接覆盖为当前登录用户。</li>
 * </ul>
 */
@Service
public class AuditLogQueryServiceImpl implements AuditLogQueryService {

    private static final DateTimeFormatter SPACE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MINUTE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int MAX_KEYWORD_LENGTH = 64;

    /** 拥有全量可见范围的角色。 */
    private static final List<String> FULL_SCOPE_ROLES = List.of("COLLEGE_ADMIN", "COUNSELOR");

    private final AuditLogQueryMapper auditLogQueryMapper;

    public AuditLogQueryServiceImpl(AuditLogQueryMapper auditLogQueryMapper) {
        this.auditLogQueryMapper = auditLogQueryMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<OperationLogRow> page(OperationLogQuery query, JwtPrincipal principal) {
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();

        String keyword = normalizeKeyword(query.keyword());
        String successFlag = normalizeResult(query.result());
        LocalDateTime startAt = parseTime(query.startTime(), false);
        LocalDateTime endAt = parseTime(query.endTime(), true);
        if (startAt != null && endAt != null && startAt.isAfter(endAt)) {
            throw new BizException(ResultCode.PARAM_INVALID, "开始时间不能晚于结束时间");
        }

        IPage<OperationLogRow> page = auditLogQueryMapper.selectLogPage(
                new Page<>(pageNumber, pageSize),
                effectiveOperatorUserId(query, principal),
                trimToNull(query.operationType()),
                trimToNull(query.targetType()),
                successFlag,
                keyword,
                startAt,
                endAt);
        List<OperationLogRow> records = page.getRecords();
        return new PageResult<>(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public OperationLogSummary summary(JwtPrincipal principal) {
        // 只有本人范围时统计也跟着收敛，避免学生看到全校今日操作量
        Long scopeUserId = hasFullScope(principal) ? null : requireUserId(principal);
        OperationLogSummary summary = auditLogQueryMapper.selectSummary(
                LocalDate.now().atStartOfDay(), scopeUserId);
        if (summary == null) {
            OperationLogSummary empty = new OperationLogSummary();
            empty.setTotalAll(0L);
            empty.setTodayTotal(0L);
            empty.setTodayFailed(0L);
            empty.setTodayAvgCostMs(0D);
            return empty;
        }
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<LoginLogRow> loginPage(LoginLogQuery query, JwtPrincipal principal) {
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();

        String keyword = normalizeKeyword(query.keyword());
        String loginResult = normalizeLoginResult(query.result());
        LocalDateTime startAt = parseTime(query.startTime(), false);
        LocalDateTime endAt = parseTime(query.endTime(), true);
        if (startAt != null && endAt != null && startAt.isAfter(endAt)) {
            throw new BizException(ResultCode.PARAM_INVALID, "开始时间不能晚于结束时间");
        }

        Long scopeUserId;
        if (hasFullScope(principal)) {
            scopeUserId = query.userId();
        } else {
            // 学生 / HR 只能看自己的登录记录，前端传的 userId 直接忽略
            scopeUserId = requireUserId(principal);
        }

        IPage<LoginLogRow> page = auditLogQueryMapper.selectLoginPage(
                new Page<>(pageNumber, pageSize),
                scopeUserId,
                loginResult,
                keyword,
                startAt,
                endAt);
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public LoginLogSummary loginSummary(JwtPrincipal principal) {
        Long scopeUserId = hasFullScope(principal) ? null : requireUserId(principal);
        LoginLogSummary summary = auditLogQueryMapper.selectLoginSummary(
                LocalDate.now().atStartOfDay(), scopeUserId);
        if (summary == null) {
            LoginLogSummary empty = new LoginLogSummary();
            empty.setTotalAll(0L);
            empty.setTodayTotal(0L);
            empty.setTodayFailed(0L);
            empty.setTodayDistinctUsers(0L);
            return empty;
        }
        return summary;
    }

    @Override
    public boolean hasFullScope(JwtPrincipal principal) {        if (principal == null) {
            return false;
        }
        if (principal.roleCodes().stream().anyMatch(FULL_SCOPE_ROLES::contains)) {
            return true;
        }
        return principal.roleCode() != null && FULL_SCOPE_ROLES.contains(principal.roleCode());
    }

    /**
     * 计算真正生效的操作人条件：全量范围用前端传的值，本人范围强制成当前登录用户。
     */
    private Long effectiveOperatorUserId(OperationLogQuery query, JwtPrincipal principal) {
        if (hasFullScope(principal)) {
            return query.operatorUserId();
        }
        return requireUserId(principal);
    }

    private Long requireUserId(JwtPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            // 已认证接口理论上拿不到 null；真拿不到就拒绝，绝不能退化成"查全部"
            throw new BizException(ResultCode.UNAUTHORIZED, "无法确定当前登录用户，拒绝查询操作日志");
        }
        return principal.userId();
    }

    private String normalizeKeyword(String keyword) {
        String value = trimToNull(keyword);
        if (value == null) {
            return null;
        }
        return value.length() > MAX_KEYWORD_LENGTH ? value.substring(0, MAX_KEYWORD_LENGTH) : value;
    }

    /** 前端传 SUCCESS / FAILURE，也兼容 true / false，最终落到 detail_json 里的布尔字面量。 */
    private String normalizeResult(String result) {
        String value = trimToNull(result);
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase();
        if ("SUCCESS".equals(upper) || "TRUE".equals(upper) || "1".equals(upper)) {
            return "true";
        }
        if ("FAILURE".equals(upper) || "FAILED".equals(upper) || "FALSE".equals(upper) || "0".equals(upper)) {
            return "false";
        }
        return value;
    }

    /** 登录结果统一成库里的枚举名：SUCCESS / FAILURE。 */
    private String normalizeLoginResult(String result) {
        String value = trimToNull(result);
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase();
        if ("SUCCESS".equals(upper) || "TRUE".equals(upper) || "1".equals(upper)) {
            return "SUCCESS";
        }
        if ("FAILURE".equals(upper) || "FAILED".equals(upper) || "FALSE".equals(upper) || "0".equals(upper)) {
            return "FAILURE";
        }
        return upper;
    }

    /**
     * 宽松解析时间：支持 {@code yyyy-MM-dd HH:mm:ss}、ISO 的 T 分隔、{@code yyyy-MM-dd HH:mm}
     * 和纯日期；解析不了返回 null（等于不过滤），不因为格式问题把查询打死。
     */
    private LocalDateTime parseTime(String raw, boolean endOfDay) {
        String value = trimToNull(raw);
        if (value == null) {
            return null;
        }
        String normalized = value.replace('T', ' ').replace('/', '-').trim();
        if (normalized.length() > 19) {
            normalized = normalized.substring(0, 19);
        }
        try {
            if (normalized.length() == 10) {
                LocalDate date = LocalDate.parse(normalized);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            if (normalized.length() == 16) {
                return LocalDateTime.parse(normalized, MINUTE_FORMAT);
            }
            return LocalDateTime.parse(normalized, SPACE_FORMAT);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
