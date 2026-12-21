package com.campus.jobagent.common.audit;

import com.campus.jobagent.common.logging.TraceIdFilter;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.task.TaskExecutor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 全局操作日志切面（成员2：文件安全与日志）。
 *
 * <p>核心约定：
 * <ul>
 *   <li>只记录成功/失败结果，绝不因为日志异常影响业务（try-catch 包裹，日志自身出错仅打 warn）；</li>
 *   <li>写库异步执行，不占用接口响应时间；</li>
 *   <li>敏感字段（password/token/jwt/授权码等）复用 auth 模块 AuthAuditService 的脱敏规则；</li>
 *   <li>入参中的文件流、请求对象只记录元信息，避免把二进制/大对象写进 JSON 字段。</li>
 * </ul>
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);

    /** detail 里单个参数值最大字符数，防止大段文本撑爆 JSON 列。 */
    private static final int MAX_ARG_VALUE_LENGTH = 200;

    /** 不参与参数序列化的类型（二进制、请求上下文等）。 */
    private static final Set<String> SKIPPED_ARG_TYPES = Set.of(
            "MultipartFile",
            "HttpServletRequest",
            "HttpServletResponse",
            "ServletRequest",
            "ServletRespons",
            "Authentication",
            "Principal",
            "JwtPrincipal",
            "BindingResult",
            "ModelMap");

    private final AuthAuditService authAuditService;
    private final TaskExecutor operationLogExecutor;

    public OperationLogAspect(AuthAuditService authAuditService, TaskExecutor operationLogExecutor) {
        this.authAuditService = authAuditService;
        this.operationLogExecutor = operationLogExecutor;
    }

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        long startAt = System.currentTimeMillis();
        Object result = null;
        Throwable failure = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable t) {
            failure = t;
            throw t;
        } finally {
            try {
                submit(joinPoint, operationLog, startAt, result, failure);
            } catch (RuntimeException ex) {
                log.warn("操作日志提交失败，已忽略: action={}, error={}", operationLog.action(), ex.getMessage());
            }
        }
    }

    private void submit(ProceedingJoinPoint joinPoint, OperationLog operationLog,
                        long startAt, Object result, Throwable failure) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String method = signature.getDeclaringType().getSimpleName() + "#" + signature.getName();
        long costMs = System.currentTimeMillis() - startAt;

        Long operatorUserId = currentUserId();
        String ip = currentIp();
        String userAgent = currentUserAgent();

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("module", operationLog.module());
        details.put("action", operationLog.action());
        details.put("method", method);
        details.put("success", failure == null);
        details.put("costMs", costMs);
        if (StringUtils.hasText(operationLog.description())) {
            details.put("description", operationLog.description());
        }
        if (failure != null) {
            details.put("error", failure.getClass().getSimpleName() + ": " + safeMessage(failure));
        }
        if (operationLog.recordArgs()) {
            Map<String, Object> args = collectArgs(signature, joinPoint.getArgs());
            if (!args.isEmpty()) {
                details.put("args", args);
            }
        }

        Long targetId = extractTargetId(joinPoint.getArgs());
        if (targetId == null) {
            // 上传类接口入参里没有 id，目标对象是方法执行后才产生的，退回从返回值取 id
            targetId = extractResultId(result);
        }
        boolean targetIdKnown = targetId != null;
        if (targetId == null) {
            // auth_operation_log 的审计契约要求 target_id 非空，缺失时用 0 占位并在 detail 里标注
            targetId = 0L;
        }
        details.put("targetIdKnown", targetIdKnown);
        // 把请求的 traceId 一起落进 detail：日志中心里点一下就能对上运行日志 / ELK
        String currentTraceId = MDC.get(TraceIdFilter.TRACE_ID);
        if (StringUtils.hasText(currentTraceId)) {
            details.put("traceId", currentTraceId);
        }
        String targetType = StringUtils.hasText(operationLog.targetType())
                ? operationLog.targetType()
                : operationLog.module();
        String operationType = operationLog.module().toUpperCase() + "." + operationLog.action();

        Long finalTargetId = targetId;
        Map<String, String> mdcContext = MDC.getCopyOfContextMap();

        // 异步落库：即使接口已经返回，也能保证日志最终一致；MDC 一并带过去，
        // 让操作日志的告警行也能带上同一条 traceId
        operationLogExecutor.execute(() -> {
            if (mdcContext != null) {
                MDC.setContextMap(mdcContext);
            }
            try {
                authAuditService.record(operatorUserId, operationType, targetType, finalTargetId,
                        details, ip, userAgent);
            } catch (RuntimeException ex) {
                log.warn("操作日志写库失败: action={}, error={}", operationType, ex.getMessage());
            } finally {
                MDC.clear();
            }
        });
    }

    /** 从 Spring Security 上下文取当前登录用户 id（未登录为 null）。 */
    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtPrincipal jwtPrincipal) {
            return jwtPrincipal.userId();
        }
        return null;
    }

    /** 取真实客户端 IP，兼容 Nginx 反向代理场景。 */
    private String currentIp() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String first = forwarded.split(",")[0].trim();
            if (StringUtils.hasText(first) && !"unknown".equalsIgnoreCase(first)) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp;
        }
        return request.getRemoteAddr();
    }

    private String currentUserAgent() {
        HttpServletRequest request = currentRequest();
        return request == null ? null : truncate(request.getHeader("User-Agent"), 255);
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequestAttributes) {
            return servletRequestAttributes.getRequest();
        }
        return null;
    }

    /** 采集入参：跳过不可序列化类型，长文本截断。 */
    private Map<String, Object> collectArgs(MethodSignature signature, Object[] args) {
        Map<String, Object> collected = new LinkedHashMap<>();
        if (args == null || args.length == 0) {
            return collected;
        }
        Parameter[] parameters = signature.getMethod().getParameters();
        for (int i = 0; i < args.length; i++) {
            Object value = args[i];
            String name = i < parameters.length ? parameters[i].getName() : ("arg" + i);
            if (value == null) {
                continue;
            }
            if (value instanceof MultipartFile file) {
                collected.put(name, Map.of(
                        "fileName", String.valueOf(file.getOriginalFilename()),
                        "size", file.getSize()));
                continue;
            }
            String simpleName = value.getClass().getSimpleName();
            String ifaceName = value instanceof MultipartFile ? "MultipartFile" : simpleName;
            if (SKIPPED_ARG_TYPES.contains(ifaceName)) {
                continue;
            }
            if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean
                    || value instanceof Enum<?>) {
                collected.put(name, truncate(String.valueOf(value), MAX_ARG_VALUE_LENGTH));
            } else {
                // 复杂对象只记类型名，body 内容由业务自己决定是否落库，避免敏感信息外泄
                collected.put(name, simpleName);
            }
        }
        return collected;
    }

    /** 约定：第一个 Long 类型入参视为目标对象 id（如 resumeId、fileId）。 */
    private Long extractTargetId(Object[] args) {
        if (args == null) {
            return null;
        }
        for (Object arg : args) {
            if (arg instanceof Long longValue) {
                return longValue;
            }
        }
        return null;
    }

    /**
     * 从返回值里取目标 id：上传类接口的 id 是执行后才产生的（如新简历 id、fileId）。
     * 只认无参 getId()，取不到就返回 null，不做任何猜测。
     */
    private Long extractResultId(Object result) {
        if (result == null) {
            return null;
        }
        Object payload = result;
        if (result instanceof com.campus.jobagent.common.api.Result<?> wrapper) {
            payload = wrapper.getData();
        }
        if (payload == null) {
            return null;
        }
        try {
            Method getId = payload.getClass().getMethod("getId");
            Object value = getId.invoke(payload);
            return value instanceof Long longValue ? longValue : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private String safeMessage(Throwable t) {
        String message = t.getMessage();
        return truncate(message == null ? t.getClass().getSimpleName() : message, MAX_ARG_VALUE_LENGTH);
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }
}
