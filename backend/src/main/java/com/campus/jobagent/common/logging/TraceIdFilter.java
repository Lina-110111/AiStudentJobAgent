package com.campus.jobagent.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 全链路 TraceId 过滤器（成员2：文件安全与日志）。
 *
 * <p>规则：
 * <ol>
 *   <li>优先复用上游（Nginx / 网关 / 其他服务）传入的 X-Trace-Id，保证一次请求在各服务中编号一致；</li>
 *   <li>上游没有传时由本服务生成 32 位无连字符 UUID；</li>
 *   <li>TraceId 同时写入 MDC（供 logback 日志模板 %X{traceId} 输出）与响应头，便于前端/测试同学把页面报错和日志对上；</li>
 *   <li>请求结束在 finally 中清理 MDC，避免线程池复用导致串号。</li>
 * </ol>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    /** MDC 中的键名，与 logback-spring.xml 的 %X{traceId} 对应。 */
    public static final String TRACE_ID = "traceId";

    /** 透传请求头 / 响应头名称。 */
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 防止上游传入超长串污染日志。 */
    private static final int MAX_TRACE_ID_LENGTH = 64;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String traceId = resolveTraceId(request);
        MDC.put(TRACE_ID, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(TRACE_ID);
        }
    }

    private String resolveTraceId(HttpServletRequest request) {
        String fromHeader = request.getHeader(TRACE_ID_HEADER);
        if (StringUtils.hasText(fromHeader) && fromHeader.length() <= MAX_TRACE_ID_LENGTH && isSafe(fromHeader)) {
            return fromHeader;
        }
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 只接受字母、数字、连字符，避免日志注入（换行等控制字符）。 */
    private boolean isSafe(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
