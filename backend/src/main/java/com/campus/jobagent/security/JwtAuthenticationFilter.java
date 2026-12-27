package com.campus.jobagent.security;

import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * JWT 认证过滤器：每个请求只执行一次，把请求头中的 Bearer 令牌转换为 SecurityContext 中的登录态。
 *
 * <p>完整鉴权分三步：</p>
 * <ol>
 *   <li>解析并验证 JWT 的签名、有效期、签发方；</li>
 *   <li>用令牌中的 jti 摘要查询 TokenSession，确认会话未被撤销、用户未被禁用；</li>
 *   <li>从数据库读取最新角色与权限，写入安全上下文，供 @PreAuthorize 使用。</li>
 * </ol>
 *
 * <p>注意：本过滤器不直接返回 401，认证失败时按匿名请求继续放行，
 * 由 SecurityConfig 的 AuthenticationEntryPoint 统一处理，避免过滤器与入口逻辑重复。</p>
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final HmacSha256Service hmacSha256Service;
    private final LoginSessionValidator loginSessionValidator;

    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            HmacSha256Service hmacSha256Service,
            LoginSessionValidator loginSessionValidator) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.hmacSha256Service = hmacSha256Service;
        this.loginSessionValidator = loginSessionValidator;
    }

    /**
     * 过滤器主流程：无令牌直接放行（公开接口），有令牌则尝试建立登录态。
     *
     * @param request     当前请求
     * @param response    当前响应
     * @param filterChain 后续过滤器链
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (!StringUtils.hasText(token)) {
            // 没有携带令牌：可能是登录、验证码等公开接口，交给后续规则判断
            filterChain.doFilter(request, response);
            return;
        }

        // 先清空上下文，防止线程池复用时残留上一个请求的登录态
        SecurityContextHolder.clearContext();
        if (jwtTokenProvider.isConfigured() && jwtTokenProvider.validate(token)) {
            // 签名与有效期通过后，还要查询数据库确认会话与权限
            authenticateFromDatabase(token, filterChain, request, response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 基于数据库完成真正的认证：会话有效性 + 用户状态 + 最新权限。
     *
     * <p>任何一步不通过都按匿名处理，不抛出异常，避免泄露「令牌有效但会话失效」等细节。</p>
     *
     * @param token       原始 JWT 字符串
     * @param filterChain 后续过滤器链
     * @param request     当前请求
     * @param response    当前响应
     */
    private void authenticateFromDatabase(
            String token,
            FilterChain filterChain,
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {
        try {
            Claims claims = jwtTokenProvider.parseClaims(token);
            JwtPrincipal tokenPrincipal = jwtTokenProvider.toPrincipal(claims);
            if (tokenPrincipal.userId() == null
                    || tokenPrincipal.userId() <= 0
                    || !StringUtils.hasText(tokenPrincipal.jti())) {
                // 缺少用户标识或 jti 的令牌无法对应服务端会话，视为无效
                filterChain.doFilter(request, response);
                return;
            }

            // 数据库只保存 jti 的 HMAC 摘要，即使会话表泄露也无法反推令牌
            String jtiHash = hmacSha256Service.hash(tokenPrincipal.jti());
            AuthenticatedLoginSession session = loginSessionValidator
                    .validate(tokenPrincipal.userId(), jtiHash)
                    .orElse(null);
            if (session == null) {
                // 会话被撤销、已过期、用户被禁用或没有角色，都会走到这里
                filterChain.doFilter(request, response);
                return;
            }

            // 权限以数据库当前值为准，而不是信任 JWT 里可能过期的声明，
            // 这样调整角色权限后无需等待令牌过期即可生效
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            session.authorityValues().forEach(value ->
                    authorities.add(new SimpleGrantedAuthority(value)));

            JwtPrincipal principal = new JwtPrincipal(
                    session.userId(),
                    session.username(),
                    session.roleCode(),
                    session.roleCodes(),
                    tokenPrincipal.jti());
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, token, authorities);
            // 把服务端会话对象挂到 details，后续数据范围校验、WebSocket 复核都能复用
            authentication.setDetails(session);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException exception) {
            SecurityContextHolder.clearContext();
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 从 Authorization 请求头中取出 Bearer 令牌。
     *
     * @param request 当前请求
     * @return 令牌字符串；未携带或格式不符时返回 null
     */
    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
