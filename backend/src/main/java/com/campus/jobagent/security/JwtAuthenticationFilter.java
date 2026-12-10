package com.campus.jobagent.security;

import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.auth.vo.TokenSessionView;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.UserAccountView;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final HmacSha256Service hmacSha256Service;
    private final TokenSessionService tokenSessionService;
    private final UserQueryService userQueryService;
    private final RolePermissionQueryService rolePermissionQueryService;

    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            HmacSha256Service hmacSha256Service,
            TokenSessionService tokenSessionService,
            UserQueryService userQueryService,
            RolePermissionQueryService rolePermissionQueryService) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.hmacSha256Service = hmacSha256Service;
        this.tokenSessionService = tokenSessionService;
        this.userQueryService = userQueryService;
        this.rolePermissionQueryService = rolePermissionQueryService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (!StringUtils.hasText(token)) {
            filterChain.doFilter(request, response);
            return;
        }

        SecurityContextHolder.clearContext();
        if (jwtTokenProvider.isConfigured() && jwtTokenProvider.validate(token)) {
            authenticateFromDatabase(token, filterChain, request, response);
            return;
        }
        filterChain.doFilter(request, response);
    }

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
                filterChain.doFilter(request, response);
                return;
            }

            String jtiHash = hmacSha256Service.hash(tokenPrincipal.jti());
            TokenSessionView session = tokenSessionService
                    .findActiveByJtiHash(jtiHash)
                    .filter(active -> tokenPrincipal.userId().equals(active.userId()))
                    .orElse(null);
            if (session == null) {
                filterChain.doFilter(request, response);
                return;
            }

            UserAccountView user = userQueryService
                    .findById(tokenPrincipal.userId())
                    .filter(account -> Integer.valueOf(1).equals(account.status()))
                    .orElse(null);
            if (user == null) {
                filterChain.doFilter(request, response);
                return;
            }

            List<String> roles =
                    rolePermissionQueryService.findRoleCodesByUserId(user.userId());
            if (roles.isEmpty()) {
                filterChain.doFilter(request, response);
                return;
            }
            List<String> permissions =
                    rolePermissionQueryService.findPermissionCodesByUserId(user.userId());

            Set<String> authorityValues = new LinkedHashSet<>();
            roles.stream()
                    .filter(StringUtils::hasText)
                    .map(role -> "ROLE_" + role)
                    .forEach(authorityValues::add);
            permissions.stream()
                    .filter(StringUtils::hasText)
                    .forEach(authorityValues::add);

            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            authorityValues.forEach(value ->
                    authorities.add(new SimpleGrantedAuthority(value)));

            JwtPrincipal principal = new JwtPrincipal(
                    user.userId(),
                    user.username(),
                    roles.get(0),
                    roles,
                    tokenPrincipal.jti());
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, token, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException exception) {
            SecurityContextHolder.clearContext();
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
