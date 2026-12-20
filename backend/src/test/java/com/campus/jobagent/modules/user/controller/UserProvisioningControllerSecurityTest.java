package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.config.SecurityConfig;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserProvisioningService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.AdminUserCreatedView;
import com.campus.jobagent.modules.user.vo.InvitationAcceptView;
import com.campus.jobagent.security.JwtAuthenticationFilter;
import com.campus.jobagent.security.JwtPrincipal;
import com.campus.jobagent.security.JwtTokenProvider;
import com.campus.jobagent.security.LoginSessionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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

@WebMvcTest(controllers = {
        UserProvisioningController.class,
        UserInvitationController.class
})
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        LoginSessionValidator.class,
        JwtTokenProvider.class
})
class UserProvisioningControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserProvisioningService provisioningService;

    @MockitoBean
    private HmacSha256Service hmacSha256Service;

    @MockitoBean
    private TokenSessionService tokenSessionService;

    @MockitoBean
    private UserQueryService userQueryService;

    @MockitoBean
    private RolePermissionQueryService rolePermissionQueryService;

    @Test
    void adminProvisioningEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/scope-options"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createUserRequiresSpecificAuthority() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .with(authentication(jwtAuthentication("api.user.page")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminWithCreateAuthorityCanCreateNonStudent() throws Exception {
        when(provisioningService.createNonStudentUser(
                any(), eq(1L), any(), any()))
                .thenReturn(new AdminUserCreatedView(
                        5L, "hr_new", List.of("HR"), "temporary-secret", true));

        mockMvc.perform(post("/api/v1/users")
                        .with(authentication(jwtAuthentication("api.user.create")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(5))
                .andExpect(jsonPath("$.data.roleCodes[0]").value("HR"));
    }

    @Test
    void invitationAcceptEndpointIsPublicButStillValidatedByController() throws Exception {
        when(provisioningService.acceptInvitation(any(), any(), any()))
                .thenReturn(new InvitationAcceptView(6L, "hr_invited", 1, List.of("HR")));

        mockMvc.perform(post("/api/v1/auth/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"raw-token","newPassword":"StrongPass#2026"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(6));
    }

    private UsernamePasswordAuthenticationToken jwtAuthentication(String authority) {
        JwtPrincipal principal = new JwtPrincipal(
                1L, "admin", "COLLEGE_ADMIN", List.of("COLLEGE_ADMIN"), "test-jti");
        return new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority(authority)));
    }

    private String createJson() {
        return """
                {
                  "username":"hr_new",
                  "realName":"新 HR",
                  "roleCodes":["HR"]
                }
                """;
    }
}
