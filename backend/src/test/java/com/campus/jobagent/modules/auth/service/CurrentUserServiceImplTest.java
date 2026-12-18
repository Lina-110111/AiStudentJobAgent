package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.vo.CurrentUserView;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.PermissionView;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrentUserServiceImplTest {

    @Mock
    private UserQueryService userQueryService;

    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    private CurrentUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CurrentUserServiceImpl(
                userQueryService,
                rolePermissionQueryService,
                studentProfileMapper);
    }

    @Test
    void returnsLatestRolesPermissionsMenusAndStudentProfile() {
        when(userQueryService.findById(1L)).thenReturn(Optional.of(activeUser()));
        when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));
        when(rolePermissionQueryService.findPermissionsByUserId(1L))
                .thenReturn(List.of(
                        new PermissionView(
                                1L, "menu.home", "首页", "MENU", "/", null, 10),
                        new PermissionView(
                                2L, "page.home", "首页", "PAGE", "/", 1L, 10),
                        new PermissionView(
                                "api.user.profile.get",
                                "查询本人档案",
                                "API",
                                "/api/v1/users/profile",
                                2L,
                                10)));
        StudentProfile profile = new StudentProfile();
        profile.setUserId(1L);
        profile.setStudentNo("20240001");
        profile.setClassId(3L);
        profile.setEducation("本科");
        profile.setGraduationYear(2028);
        when(studentProfileMapper.selectByUserId(1L)).thenReturn(profile);

        CurrentUserView result = service.getCurrentUser(1L);

        assertEquals(List.of("STUDENT"), result.roles());
        assertEquals(
                List.of("menu.home", "page.home", "api.user.profile.get"),
                result.permissions());
        assertEquals(List.of("menu.home"), result.menuPermissions());
        assertEquals(1, result.menus().size());
        assertEquals("menu.home", result.menus().get(0).code());
        assertEquals("page.home", result.menus().get(0).children().get(0).code());
        assertNotNull(result.studentProfile());
        assertEquals("20240001", result.studentProfile().studentNo());
        assertFalse(result.toString().contains("passwordHash"));
    }

    @Test
    void nonStudentDoesNotLoadStudentProfile() {
        when(userQueryService.findById(2L)).thenReturn(Optional.of(
                new UserAccountView(
                        2L,
                        "hr01",
                        "企业 HR",
                        null,
                        "hr@example.com",
                        LocalDateTime.now(),
                        1,
                        false)));
        when(rolePermissionQueryService.findRoleCodesByUserId(2L))
                .thenReturn(List.of("HR"));
        when(rolePermissionQueryService.findPermissionsByUserId(2L))
                .thenReturn(List.of(
                        new PermissionView(
                                "data.company", "HR所属企业数据", "DATA", null, null, 20)));

        CurrentUserView result = service.getCurrentUser(2L);

        assertEquals(List.of("HR"), result.roles());
        assertNull(result.studentProfile());
        assertEquals(List.of(), result.menuPermissions());
    }

    private UserAccountView activeUser() {
        return new UserAccountView(
                1L,
                "student01",
                "张同学",
                "13800000000",
                "student@example.com",
                LocalDateTime.now(),
                1,
                false);
    }
}
