package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.config.SecurityConfig;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.user.service.PersonalProfileService;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserAdminService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.PasswordResetResultView;
import com.campus.jobagent.security.JwtAuthenticationFilter;
import com.campus.jobagent.security.JwtPrincipal;
import com.campus.jobagent.security.JwtTokenProvider;
import com.campus.jobagent.security.LoginSessionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserManagementController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        LoginSessionValidator.class,
        JwtTokenProvider.class
})
class UserManagementControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAdminService userAdminService;

    @MockitoBean
    private PersonalProfileService personalProfileService;

    @MockitoBean
    private HmacSha256Service hmacSha256Service;

    @MockitoBean
    private TokenSessionService tokenSessionService;

    @MockitoBean
    private UserQueryService userQueryService;

    @MockitoBean
    private RolePermissionQueryService rolePermissionQueryService;

    @Test
    void userPageRequiresAuthenticationAndPermission() throws Exception {
        mockMvc.perform(get("/api/v1/users/page"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/page")
                        .with(authentication(jwtAuthentication("data.self"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        when(userAdminService.page(eq(1L), any()))
                .thenReturn(new PageResult<>(List.of(), 0, 1, 10));
        mockMvc.perform(get("/api/v1/users/page")
                        .with(authentication(jwtAuthentication("api.user.page"))))
                .andExpect(status().isOk());
    }

    @Test
    void passwordResetRequiresSpecificPermission() throws Exception {
        mockMvc.perform(post("/api/v1/users/2/password-reset")
                        .with(authentication(jwtAuthentication("api.user.page"))))
                .andExpect(status().isForbidden());

        when(userAdminService.resetPassword(eq(1L), eq(2L), any(), any()))
                .thenReturn(new PasswordResetResultView(2L, "temp", true, 1));
        mockMvc.perform(post("/api/v1/users/2/password-reset")
                        .with(authentication(
                                jwtAuthentication("api.user.password-reset"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));
    }

    private UsernamePasswordAuthenticationToken jwtAuthentication(String authority) {
        JwtPrincipal principal = new JwtPrincipal(
                1L,
                "admin",
                "COLLEGE_ADMIN",
                List.of("COLLEGE_ADMIN"),
                "test-jti");
        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority(authority)));
    }
}
