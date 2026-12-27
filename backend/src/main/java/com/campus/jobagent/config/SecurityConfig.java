package com.campus.jobagent.config;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * Spring Security 总配置：整个系统「鉴权 + 授权」的入口。
 *
 * <p>职责划分：</p>
 * <ul>
 *   <li>鉴权（你是谁）：由 {@link JwtAuthenticationFilter} 解析 JWT 并校验 TokenSession；</li>
 *   <li>授权（你能做什么）：由本类的 URL 规则和 Controller 上的 {@code @PreAuthorize} 完成；</li>
 *   <li>异常出口：未认证统一 401、已认证但无权限统一 403，响应体为项目统一的 Result 结构。</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity // 开启方法级安全注解，Controller 上的 @PreAuthorize 才能生效
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    /** 允许跨域的前端来源，多个用逗号分隔；部署环境由 docker-compose 注入 https://localhost:8443 */
    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private String allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, ObjectMapper objectMapper) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.objectMapper = objectMapper;
    }

    /**
     * 构建安全过滤器链，所有 HTTP 请求都按这里的规则放行或拦截。
     *
     * <p>执行顺序：CORS 预检 → 白名单判断 → JWT 过滤器 → 方法级 @PreAuthorize。</p>
     *
     * @param http Spring Security 提供的链式配置器
     * @return 组装完成的过滤器链
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 认证信息放在 Authorization 请求头而非 Cookie，不存在 CSRF 利用面，因此关闭
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // STATELESS：不使用 HttpSession 保存认证状态；
                // 注意这不等于「没有服务端会话」，登录会话由 TokenSession 维护，可主动撤销
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 浏览器跨域预检 OPTIONS 不带凭证，必须放行，否则正式请求发不出去
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 健康检查与 WebSocket 握手放行：握手的身份由一次性 Ticket 在拦截器中单独校验
                        .requestMatchers("/api/v1/health", "/error", "/ws/notifications").permitAll()
                        // 登录前必须可访问的公开接口（仅限 POST，避免扩大攻击面）
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/captcha",
                                "/api/v1/auth/email-code",
                                "/api/v1/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/invitations/accept"
                        ).permitAll()
                        // 其余请求一律要求已认证，具体权限再交给 @PreAuthorize
                        .anyRequest().authenticated())
                .exceptionHandling(handler -> handler
                        // 未登录或令牌失效：401
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        Result.fail(ResultCode.UNAUTHORIZED)))
                        // 已登录但权限不足：403
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                                        Result.fail(ResultCode.FORBIDDEN))))
                // JWT 过滤器放在用户名密码过滤器之前，保证后续授权能拿到登录态
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 跨域配置：只允许白名单内的前端来源携带凭证访问。
     *
     * @return CORS 配置源，对所有路径生效
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L); // 预检结果缓存 1 小时，减少 OPTIONS 请求次数
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /**
     * 以项目统一的 JSON 结构写出安全异常响应，避免默认跳转到 HTML 错误页。
     *
     * @param response HTTP 响应
     * @param status   HTTP 状态码（401 或 403）
     * @param result   统一响应体
     * @throws IOException 写出响应体失败时抛出
     */
    private void writeError(HttpServletResponse response, int status, Result<?> result)
            throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
}
