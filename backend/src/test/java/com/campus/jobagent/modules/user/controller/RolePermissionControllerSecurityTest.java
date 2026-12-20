package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.config.SecurityConfig;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.user.service.PermissionTreeService;
import com.campus.jobagent.modules.user.service.RolePermissionAdminService;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.RolePermissionReadService;
import com.campus.jobagent.modules.user.service.RoleQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.security.JwtAuthenticationFilter;
import com.campus.jobagent.security.JwtPrincipal;
import com.campus.jobagent.security.JwtTokenProvider;
import com.campus.jobagent.security.LoginSessionValidator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {RoleController.class, PermissionController.class})
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        LoginSessionValidator.class,
        JwtTokenProvider.class
})
class RolePermissionControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoleQueryService roleQueryService;

    @MockitoBean
    private RolePermissionReadService rolePermissionReadService;

    @MockitoBean
    private RolePermissionAdminService rolePermissionAdminService;

    @MockitoBean
    private PermissionTreeService permissionTreeService;

    @MockitoBean
    private HmacSha256Service hmacSha256Service;

    @MockitoBean
    private TokenSessionService tokenSessionService;

    @MockitoBean
    private UserQueryService userQueryService;

    @MockitoBean
    private RolePermissionQueryService rolePermissionQueryService;

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/roles/page"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/roles/1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/roles/STUDENT/permissions"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/permissions/tree"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/roles/STUDENT/permissions")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"permissionIds\":[]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rolePermissionWriteRequiresUpdateAuthority() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/roles/STUDENT/permissions")
                        .with(authentication(jwtAuthentication("api.role.permission.get")))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"permissionIds\":[]}"))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "COUNSELOR", "HR"})
    void nonAdminRolesCannotQueryGlobalManagementData(String roleCode)
            throws Exception {
        mockMvc.perform(get("/api/v1/roles/page")
                        .with(authentication(jwtAuthentication("ROLE_" + roleCode))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/permissions/tree")
                        .with(authentication(jwtAuthentication("ROLE_" + roleCode))))
                .andExpect(status().isForbidden());
    }

    @Test
    void collegeAdminWithoutSpecificAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/roles/page")
                        .with(authentication(jwtAuthentication("ROLE_COLLEGE_ADMIN"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void correspondingAuthoritiesAllowRoleAndPermissionQueries() throws Exception {
        mockMvc.perform(get("/api/v1/roles/page")
                        .with(authentication(jwtAuthentication("api.role.list"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/roles/1")
                        .with(authentication(jwtAuthentication("api.role.list"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/roles/STUDENT/permissions")
                        .with(authentication(
                                jwtAuthentication("api.role.permission.get"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/permissions/tree")
                        .with(authentication(
                                jwtAuthentication("api.permission.tree"))))
                .andExpect(status().isOk());
    }

    private UsernamePasswordAuthenticationToken jwtAuthentication(
            String... authorities) {
        JwtPrincipal principal = new JwtPrincipal(
                1L,
                "admin",
                "COLLEGE_ADMIN",
                List.of("COLLEGE_ADMIN"),
                "test-jti");
        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList());
    }
}
