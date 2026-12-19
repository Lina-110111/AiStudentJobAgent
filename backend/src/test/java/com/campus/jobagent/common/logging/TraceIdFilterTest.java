package com.campus.jobagent.common.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TraceId 过滤器单元测试（成员2）：验证生成/透传/响应头/上下文清理。
 */
class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    @DisplayName("无上游 TraceId 时自动生成 32 位，并回写响应头")
    void shouldGenerateTraceIdWhenAbsent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/resumes/upload");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> inChain.set(MDC.get(TraceIdFilter.TRACE_ID)));

        assertThat(inChain.get()).hasSize(32).matches("[a-f0-9]{32}");
        assertThat(response.getHeader(TraceIdFilter.TRACE_ID_HEADER)).isEqualTo(inChain.get());
        // 请求结束后必须清理，避免线程池复用串号
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isNull();
    }

    @Test
    @DisplayName("上游已带 X-Trace-Id 时原样沿用，保证跨服务链路一致")
    void shouldReuseUpstreamTraceId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/health");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "upstream-trace-0001");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> inChain.set(MDC.get(TraceIdFilter.TRACE_ID)));

        assertThat(inChain.get()).isEqualTo("upstream-trace-0001");
        assertThat(response.getHeader(TraceIdFilter.TRACE_ID_HEADER)).isEqualTo("upstream-trace-0001");
    }

    @Test
    @DisplayName("上游传入含控制字符的非法值时不采信，改为重新生成")
    void shouldIgnoreUnsafeUpstreamTraceId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/health");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "evil\r\ninjected");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> inChain.set(MDC.get(TraceIdFilter.TRACE_ID)));

        assertThat(inChain.get()).hasSize(32).doesNotContain("\n").doesNotContain("\r");
    }
}
