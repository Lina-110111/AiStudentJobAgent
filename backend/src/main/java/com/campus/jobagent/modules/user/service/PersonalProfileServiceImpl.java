package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.user.dto.SelfProfileUpdateRequest;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;
import com.campus.jobagent.modules.user.vo.StudentProfileDetailView;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import com.campus.jobagent.modules.user.vo.UserProfileView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Service
public class PersonalProfileServiceImpl implements PersonalProfileService {

    private final UserQueryService userQueryService;
    private final RolePermissionQueryService rolePermissionQueryService;
    private final StudentProfileMapper studentProfileMapper;
    private final SysUserMapper userMapper;
    private final AuthAuditService auditService;

    public PersonalProfileServiceImpl(
            UserQueryService userQueryService,
            RolePermissionQueryService rolePermissionQueryService,
            StudentProfileMapper studentProfileMapper,
            SysUserMapper userMapper,
            AuthAuditService auditService) {
        this.userQueryService = userQueryService;
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.studentProfileMapper = studentProfileMapper;
        this.userMapper = userMapper;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileView getProfile(Long userId) {
        return buildProfile(userId);
    }

    @Override
    @Transactional
    public UserProfileView updateProfile(
            Long userId,
            SelfProfileUpdateRequest request,
            String ipAddress,
            String userAgent) {
        UserProfileView current = buildProfile(userId);
        boolean student = current.roles().stream()
                .anyMatch(role -> RoleCode.STUDENT.name().equals(role.roleCode()));
        if (!student && hasStudentFields(request)) {
            throw new BizException(
                    ResultCode.PARAM_INVALID,
                    "非学生账号不能维护学生档案字段");
        }
        if (student && current.studentProfile() == null) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "学生档案不存在，请联系管理员处理");
        }

        int userUpdated = userMapper.updateManagedProfile(
                userId,
                request.realName().trim(),
                trimToNull(request.phone()));
        if (userUpdated != 1) {
            throw new BizException(ResultCode.CONFLICT, "个人资料更新失败");
        }
        if (student) {
            int profileUpdated = studentProfileMapper.updateSelfProfile(
                    userId,
                    trimToNull(request.education()),
                    request.graduationYear(),
                    trimToNull(request.skills()),
                    trimToNull(request.jobIntention()));
            if (profileUpdated != 1) {
                throw new BizException(ResultCode.CONFLICT, "学生档案更新失败");
            }
        }
        auditService.record(
                userId,
                "SELF_PROFILE_UPDATED",
                "USER",
                userId,
                Map.of(
                        "changedFields",
                        student
                                ? List.of(
                                        "realName",
                                        "phone",
                                        "studentProfile")
                                : List.of("realName", "phone")),
                ipAddress,
                userAgent);
        return buildProfile(userId);
    }

    private UserProfileView buildProfile(Long userId) {
        UserAccountView user = userQueryService.findById(userId)
                .filter(account -> Integer.valueOf(1).equals(account.status()))
                .orElseThrow(() -> new BizException(
                        ResultCode.UNAUTHORIZED,
                        "用户不存在或已被停用"));
        List<RoleSummaryView> roles =
                rolePermissionQueryService.findRolesByUserId(userId);
        StudentProfile profile = studentProfileMapper.selectByUserId(userId);
        return new UserProfileView(user, roles, toStudentProfileView(profile));
    }

    private StudentProfileDetailView toStudentProfileView(StudentProfile profile) {
        if (profile == null) {
            return null;
        }
        return new StudentProfileDetailView(
                profile.getStudentNo(),
                profile.getClassId(),
                profile.getEducation(),
                profile.getGraduationYear(),
                profile.getSkills(),
                profile.getJobIntention());
    }

    private boolean hasStudentFields(SelfProfileUpdateRequest request) {
        return StringUtils.hasText(request.education())
                || request.graduationYear() != null
                || StringUtils.hasText(request.skills())
                || StringUtils.hasText(request.jobIntention());
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
