package com.campus.jobagent.config;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.redis.RedisRateLimiter;
import com.campus.jobagent.modules.auth.controller.AuthController;
import com.campus.jobagent.modules.auth.controller.AuthExceptionHandler;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.AuthService;
import com.campus.jobagent.modules.auth.service.CaptchaService;
import com.campus.jobagent.modules.auth.service.CurrentUserService;
import com.campus.jobagent.modules.auth.service.EmailCodeService;
import com.campus.jobagent.modules.auth.service.StudentRegistrationService;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.security.JwtAuthenticationFilter;
import com.campus.jobagent.security.JwtTokenProvider;
import com.campus.jobagent.security.LoginSessionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        LoginSessionValidator.class,
        JwtTokenProvider.class,
        AuthExceptionHandler.class,
        SecurityConfigTest.TestProtectedController.class
})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CaptchaService captchaService;

    @MockitoBean
    private EmailCodeService emailCodeService;

    @MockitoBean
    private StudentRegistrationService studentRegistrationService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private CurrentUserService currentUserService;

    @MockitoBean
    private HmacSha256Service hmacSha256Service;

    @MockitoBean
    private TokenSessionService tokenSessionService;

    @MockitoBean
    private UserQueryService userQueryService;

    @MockitoBean
    private RolePermissionQueryService rolePermissionQueryService;

    @MockitoBean
    private RedisRateLimiter redisRateLimiter;

    @Test
    void publicAuthEndpointsAreReachableWithoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/captcha")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"MATH","scene":"LOGIN"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/email-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email":"student@example.com",
                                  "purpose":"REGISTER",
                                  "captchaChallengeId":"captcha-id",
                                  "captchaAnswer":"7"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "account":"student01",
                                  "password":"StrongPass#2026",
                                  "captchaChallengeId":"captcha-id",
                                  "captchaAnswer":"7"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void protectedAuthEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        mockMvc.perform(put("/api/v1/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"OldPass#2026","newPassword":"NewPass#2026"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void authenticatedUserWithoutPermissionReceivesForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/test/protected"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/test/protected")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .user("student").authorities(
                                        new org.springframework.security.core.authority
                                                .SimpleGrantedAuthority("data.self"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void methodSecurityAcceptsMatchingAuthority() throws Exception {
        mockMvc.perform(get("/api/v1/test/protected")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .user("admin").authorities(
                                        new org.springframework.security.core.authority
                                                .SimpleGrantedAuthority("api.user.create"))))
                .andExpect(status().isOk());
    }

    private String registerJson() {
        return """
                {
                  "username":"student01",
                  "password":"StrongPass#2026",
                  "realName":"张同学",
                  "email":"student@example.com",
                  "emailCode":"123456",
                  "captchaChallengeId":"captcha-id",
                  "captchaAnswer":"7",
                  "phone":"13800000000",
                  "studentNo":"20240001",
                  "classId":3,
                  "education":"本科",
                  "graduationYear":2028,
                  "skills":"Java",
                  "jobIntention":"后端开发"
                }
                """;
    }

    @RestController
    static class TestProtectedController {

        @GetMapping("/api/v1/test/protected")
        @PreAuthorize("hasAuthority('api.user.create')")
        Result<String> protectedEndpoint() {
            return Result.ok("OK");
        }
    }
}
