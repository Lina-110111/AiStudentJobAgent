package com.campus.jobagent.modules.audit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.SecurityEventQuery;
import com.campus.jobagent.modules.audit.mapper.SecurityLogQueryMapper;
import com.campus.jobagent.modules.audit.service.SecurityLogQueryService;
import com.campus.jobagent.modules.audit.vo.LoginLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.SecuritySummary;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 安全日志查询实现（成员2：安全日志页面）。
 *
 * <p><b>权限</b>：接口层用 {@code @PreAuthorize} 卡一遍权限码，服务层再兜一层角色校验，
 * 避免以后有人误把这条菜单授权给别的角色，导致学生能翻全校的登录失败记录。
 *
 * <p><b>数据范围</b>：只给院系管理员，因此全部是全量查询，不做按人收敛；
 * 需要看某个人的记录时用关键字匹配账号或姓名。
 */
@Service
public class SecurityLogQueryServiceImpl implements SecurityLogQueryService {

    /** 允许访问安全日志的角色，与库里 page.auth.log 的授权保持一致。 */
    private static final String SECURITY_LOG_ROLE = "COLLEGE_ADMIN";

    /** 可疑 IP 的判定阈值：24h 内同一 IP 失败次数达到该值即列出。 */
    private static final long SUSPICIOUS_IP_THRESHOLD = 3L;

    private static final DateTimeFormatter SPACE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MINUTE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int MAX_KEYWORD_LENGTH = 64;

    private final SecurityLogQueryMapper securityLogQueryMapper;

    public SecurityLogQueryServiceImpl(SecurityLogQueryMapper securityLogQueryMapper) {
        this.securityLogQueryMapper = securityLogQueryMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<LoginLogRow> loginAuditPage(SecurityEventQuery query, JwtPrincipal principal) {
        requireSecurityLogRole(principal);
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();

        TimeWindow window = resolveWindow(query);
        IPage<LoginLogRow> page = securityLogQueryMapper.selectLoginAuditPage(
                new Page<>(pageNumber, pageSize),
                normalizeLoginResult(query.result()),
                trimToNull(query.failureReason()),
                trimToNull(query.ipAddress()),
                normalizeKeyword(query.keyword()),
                window.startAt(),
                window.endAt());
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<OperationLogRow> failedOperationPage(SecurityEventQuery query, JwtPrincipal principal) {
        requireSecurityLogRole(principal);
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();

        TimeWindow window = resolveWindow(query);
        IPage<OperationLogRow> page = securityLogQueryMapper.selectFailedOperationPage(
                new Page<>(pageNumber, pageSize),
                normalizeKeyword(query.keyword()),
                window.startAt(),
                window.endAt());
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public SecuritySummary summary(JwtPrincipal principal) {
        requireSecurityLogRole(principal);
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();

        SecuritySummary summary = new SecuritySummary();
        Map<String, Object> stats = securityLogQueryMapper.selectLoginStats(dayStart);
        summary.setTodaySuccess(asLong(stats, "todaySuccess"));
        summary.setTodayFailed(asLong(stats, "todayFailed"));
        summary.setTodayDistinctAccounts(asLong(stats, "todayDistinctAccounts"));

        Long failedOperations = securityLogQueryMapper.selectFailedOperationCount(dayStart);
        summary.setTodayFailedOperations(failedOperations == null ? 0L : failedOperations);

        List<SecuritySummary.FailureReason> reasons = new ArrayList<>();
        for (Map<String, Object> row : securityLogQueryMapper.selectFailureReasons(dayStart)) {
            SecuritySummary.FailureReason reason = new SecuritySummary.FailureReason();
            reason.setReason(asString(row, "reason"));
            reason.setCount(asLong(row, "count"));
            reasons.add(reason);
        }
        summary.setFailureReasons(reasons);

        List<SecuritySummary.SuspiciousIp> ips = new ArrayList<>();
        for (Map<String, Object> row : securityLogQueryMapper.selectSuspiciousIps(
                LocalDateTime.now().minusHours(24), SUSPICIOUS_IP_THRESHOLD)) {
            SecuritySummary.SuspiciousIp ip = new SecuritySummary.SuspiciousIp();
            ip.setIpAddress(asString(row, "ipAddress"));
            ip.setFailedCount(asLong(row, "failedCount"));
            ip.setAccountCount(asLong(row, "accountCount"));
            ips.add(ip);
        }
        summary.setSuspiciousIps(ips);
        return summary;
    }

    private void requireSecurityLogRole(JwtPrincipal principal) {
        if (principal == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "未登录，无法查询安全日志");
        }
        boolean allowed = principal.roleCodes().contains(SECURITY_LOG_ROLE)
                || SECURITY_LOG_ROLE.equals(principal.roleCode());
        if (!allowed) {
            throw new BizException(ResultCode.FORBIDDEN, "只有院系管理员可以查看安全日志");
        }
    }

    private TimeWindow resolveWindow(SecurityEventQuery query) {
        LocalDateTime startAt = parseTime(query.startTime(), false);
        LocalDateTime endAt = parseTime(query.endTime(), true);
        if (startAt != null && endAt != null && startAt.isAfter(endAt)) {
            throw new BizException(ResultCode.PARAM_INVALID, "开始时间不能晚于结束时间");
        }
        return new TimeWindow(startAt, endAt);
    }

    /** 结果统一成库里的枚举名：SUCCESS / FAILURE。 */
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

    private String normalizeKeyword(String keyword) {
        String value = trimToNull(keyword);
        if (value == null) {
            return null;
        }
        return value.length() > MAX_KEYWORD_LENGTH ? value.substring(0, MAX_KEYWORD_LENGTH) : value;
    }

    /** 与操作日志页面同款宽松时间解析，解析失败按"不过滤"处理，不把查询打死。 */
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

    private Long asLong(Map<String, Object> row, String key) {
        if (row == null) {
            return 0L;
        }
        Object value = row.get(key);
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private String asString(Map<String, Object> row, String key) {
        if (row == null) {
            return null;
        }
        Object value = row.get(key);
        return value == null ? null : value.toString();
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private record TimeWindow(LocalDateTime startAt, LocalDateTime endAt) {
    }
}
