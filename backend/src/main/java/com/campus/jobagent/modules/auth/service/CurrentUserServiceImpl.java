package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.vo.CurrentUserView;
import com.campus.jobagent.modules.auth.vo.LoginUserView;
import com.campus.jobagent.modules.auth.vo.MenuNodeView;
import com.campus.jobagent.modules.auth.vo.StudentProfileView;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.PermissionView;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Comparator;

@Service
public class CurrentUserServiceImpl implements CurrentUserService {

    private final UserQueryService userQueryService;
    private final RolePermissionQueryService rolePermissionQueryService;
    private final StudentProfileMapper studentProfileMapper;

    public CurrentUserServiceImpl(
            UserQueryService userQueryService,
            RolePermissionQueryService rolePermissionQueryService,
            StudentProfileMapper studentProfileMapper) {
        this.userQueryService = userQueryService;
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.studentProfileMapper = studentProfileMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserView getCurrentUser(Long userId) {
        UserAccountView user = userQueryService.findById(userId)
                .filter(account -> Integer.valueOf(1).equals(account.status()))
                .orElseThrow(() -> new BizException(
                        ResultCode.UNAUTHORIZED,
                        "用户不存在或已被停用"));

        List<String> roles =
                rolePermissionQueryService.findRoleCodesByUserId(userId);
        List<PermissionView> permissionDetails =
                rolePermissionQueryService.findPermissionsByUserId(userId);
        List<String> permissions = permissionDetails.stream()
                .map(PermissionView::permissionCode)
                .distinct()
                .toList();
        List<String> menuPermissions = permissionDetails.stream()
                .filter(permission -> "MENU".equals(permission.permissionType()))
                .map(PermissionView::permissionCode)
                .distinct()
                .toList();

        StudentProfileView studentProfile = null;
        if (roles.contains(RoleCode.STUDENT.name())) {
            StudentProfile profile = studentProfileMapper.selectByUserId(userId);
            if (profile != null) {
                studentProfile = new StudentProfileView(
                        profile.getUserId(),
                        profile.getStudentNo(),
                        profile.getClassId(),
                        profile.getEducation(),
                        profile.getGraduationYear(),
                        profile.getSkills(),
                        profile.getJobIntention());
            }
        }

        LoginUserView loginUser = new LoginUserView(
                user.userId(),
                user.username(),
                user.realName(),
                user.email(),
                user.mustChangePassword());
        return new CurrentUserView(
                loginUser,
                user.emailVerifiedAt() != null,
                roles,
                permissions,
                menuPermissions,
                studentProfile,
                buildMenus(permissionDetails));
    }

    private List<MenuNodeView> buildMenus(List<PermissionView> details) {
        List<PermissionView> pages = details.stream()
                .filter(item -> "PAGE".equals(item.permissionType()))
                .filter(item -> item.permissionId() != null && item.parentId() != null)
                .toList();
        return details.stream()
                .filter(item -> "MENU".equals(item.permissionType()))
                .filter(item -> item.permissionId() != null)
                .sorted(Comparator
                        .comparing((PermissionView item) ->
                                item.sortNo() == null ? Integer.MAX_VALUE : item.sortNo())
                        .thenComparing(PermissionView::permissionId))
                .map(menu -> {
                    List<MenuNodeView> children = pages.stream()
                            .filter(page -> menu.permissionId().equals(page.parentId()))
                            .sorted(Comparator
                                    .comparing((PermissionView item) ->
                                            item.sortNo() == null ? Integer.MAX_VALUE : item.sortNo())
                                    .thenComparing(PermissionView::permissionId))
                            .map(page -> new MenuNodeView(
                                    page.permissionId(), page.permissionCode(), page.permissionName(),
                                    page.resourcePath(), page.permissionType(), page.sortNo(),
                                    List.of()))
                            .toList();
                    return new MenuNodeView(
                            menu.permissionId(), menu.permissionCode(), menu.permissionName(),
                            menu.resourcePath(), menu.permissionType(), menu.sortNo(), children);
                })
                .filter(menu -> !menu.children().isEmpty())
                .toList();
    }
}
