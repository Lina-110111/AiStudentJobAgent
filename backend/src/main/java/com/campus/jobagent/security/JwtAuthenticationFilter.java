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
            AuthenticatedLoginSession session = loginSessionValidator
                    .validate(tokenPrincipal.userId(), jtiHash)
                    .orElse(null);
            if (session == null) {
                filterChain.doFilter(request, response);
                return;
            }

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
            authentication.setDetails(session);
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
