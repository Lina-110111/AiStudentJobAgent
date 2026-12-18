package com.campus.jobagent.modules.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.auth.entity.AuthLoginLog;
import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import com.campus.jobagent.modules.auth.mapper.AuthLoginLogMapper;
import com.campus.jobagent.modules.auth.mapper.AuthOperationLogMapper;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.auth.service.PasswordService;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.user.dto.AdminUserUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserLogPageQuery;
import com.campus.jobagent.modules.user.dto.UserPageQuery;
import com.campus.jobagent.modules.user.entity.OrgClass;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.OrgClassMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.mapper.SysUserRoleMapper;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import com.campus.jobagent.modules.user.vo.LoginLogView;
import com.campus.jobagent.modules.user.vo.OperationLogView;
import com.campus.jobagent.modules.user.vo.PasswordResetResultView;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;
import com.campus.jobagent.modules.user.vo.StudentProfileDetailView;
import com.campus.jobagent.modules.user.vo.UserDataScopeView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserListItemView;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserAdminServiceImpl implements UserAdminService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final StudentProfileMapper studentProfileMapper;
    private final OrgClassMapper orgClassMapper;
    private final RolePermissionQueryService rolePermissionQueryService;
    private final DataScopeService dataScopeService;
    private final AuthAuditService auditService;
    private final PasswordService passwordService;
    private final TokenSessionService tokenSessionService;
    private final AuthLoginLogMapper loginLogMapper;
    private final AuthOperationLogMapper operationLogMapper;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public UserAdminServiceImpl(
            SysUserMapper userMapper,
            SysRoleMapper roleMapper,
            SysUserRoleMapper userRoleMapper,
            StudentProfileMapper studentProfileMapper,
            OrgClassMapper orgClassMapper,
            RolePermissionQueryService rolePermissionQueryService,
            DataScopeService dataScopeService,
            AuthAuditService auditService,
            PasswordService passwordService,
            TokenSessionService tokenSessionService,
            AuthLoginLogMapper loginLogMapper,
            AuthOperationLogMapper operationLogMapper,
            @Qualifier("authClock") Clock clock) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.studentProfileMapper = studentProfileMapper;
        this.orgClassMapper = orgClassMapper;
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
        this.passwordService = passwordService;
        this.tokenSessionService = tokenSessionService;
        this.loginLogMapper = loginLogMapper;
        this.operationLogMapper = operationLogMapper;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<UserListItemView> page(
            Long operatorUserId,
            UserPageQuery query) {
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();
        List<Long> accessibleUserIds = isCollegeAdmin(operatorUserId)
                ? userMapper.selectAllNonDeletedIds()
                : dataScopeService.getAccessibleUserIds(operatorUserId).stream()
                        .sorted()
                        .toList();
        if (accessibleUserIds.isEmpty()) {
            return new PageResult<>(List.of(), 0, pageNumber, pageSize);
        }

        IPage<SysUser> result = userMapper.selectAdminPage(
                new Page<>(pageNumber, pageSize),
                accessibleUserIds,
                trimToNull(query.username()),
                trimToNull(query.realName()),
                trimToNull(query.email()),
                trimToNull(query.phone()),
                trimToNull(query.roleCode()),
                query.status());
        Map<Long, List<RoleSummaryView>> rolesByUser = rolesForUsers(
                result.getRecords().stream().map(SysUser::getId).toList());
        List<UserListItemView> records = result.getRecords().stream()
                .map(user -> new UserListItemView(
                        user.getId(),
                        user.getUsername(),
                        user.getRealName(),
                        user.getPhone(),
                        user.getEmail(),
                        user.getStatus(),
                        user.getCreatedAt(),
                        rolesByUser.getOrDefault(user.getId(), List.of())))
                .toList();
        return new PageResult<>(
                records,
                result.getTotal(),
                result.getCurrent(),
                result.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetailView detail(Long operatorUserId, Long targetUserId) {
        SysUser user = requireAccessibleUser(operatorUserId, targetUserId);
        List<RoleSummaryView> roles =
                rolePermissionQueryService.findRolesByUserId(targetUserId);
        StudentProfile profile = studentProfileMapper.selectByUserId(targetUserId);
        return toDetailView(user, roles, profile);
    }

    @Override
    @Transactional
    public UserDetailView update(
            Long operatorUserId,
            Long targetUserId,
            AdminUserUpdateRequest request,
            String ipAddress,
            String userAgent) {
        SysUser user = requireAccessibleUser(operatorUserId, targetUserId);
        List<RoleSummaryView> roles =
                rolePermissionQueryService.findRolesByUserId(targetUserId);
        boolean student = hasRole(roles, RoleCode.STUDENT);
        StudentProfile profile = studentProfileMapper.selectByUserId(targetUserId);
        List<String> changedFields = new ArrayList<>();

        try {
            int userUpdated = userMapper.updateManagedProfile(
                    targetUserId,
                    request.realName().trim(),
                    trimToNull(request.phone()));
            if (userUpdated != 1) {
                throw new BizException(ResultCode.CONFLICT, "用户资料更新失败");
            }
            changedFields.add("realName");
            changedFields.add("phone");

            if (student) {
                if (profile == null
                        && (!StringUtils.hasText(request.studentNo())
                        || request.classId() == null)) {
                    throw new BizException(
                            ResultCode.CONFLICT,
                            "学生档案缺失，请补充学号和班级");
                }
                String studentNo = StringUtils.hasText(request.studentNo())
                        ? request.studentNo().trim()
                        : profile.getStudentNo();
                Long classId = request.classId() != null
                        ? request.classId()
                        : profile.getClassId();
                if (profile == null) {
                    StudentProfile created = new StudentProfile();
                    created.setUserId(targetUserId);
                    created.setStudentNo(studentNo);
                    created.setClassId(classId);
                    created.setEducation(trimToNull(request.education()));
                    created.setGraduationYear(request.graduationYear());
                    created.setSkills(trimToNull(request.skills()));
                    created.setJobIntention(trimToNull(request.jobIntention()));
                    studentProfileMapper.insert(created);
                } else {
                    int profileUpdated = studentProfileMapper.updateManagedProfile(
                            targetUserId,
                            studentNo,
                            classId,
                            trimToNull(request.education()),
                            request.graduationYear(),
                            trimToNull(request.skills()),
                            trimToNull(request.jobIntention()));
                    if (profileUpdated != 1) {
                        throw new BizException(
                                ResultCode.CONFLICT,
                                "学生档案更新失败");
                    }
                }
                changedFields.add("studentProfile");
            } else if (hasStudentProfileFields(request)) {
                throw new BizException(
                        ResultCode.PARAM_INVALID,
                        "非学生账号不能维护学生档案字段");
            }
        } catch (DataIntegrityViolationException exception) {
            throw new BizException(ResultCode.CONFLICT, "学号或班级信息冲突");
        }

        auditService.record(
                operatorUserId,
                "USER_PROFILE_UPDATED",
                "USER",
                targetUserId,
                Map.of("changedFields", changedFields),
                ipAddress,
                userAgent);
        return toDetailView(
                userMapper.selectById(targetUserId),
                roles,
                studentProfileMapper.selectByUserId(targetUserId));
    }

    @Override
    @Transactional
    public void updateStatus(
            Long operatorUserId,
            Long targetUserId,
            Integer status,
            String ipAddress,
            String userAgent) {
        if (operatorUserId.equals(targetUserId)) {
            throw new BizException(ResultCode.CONFLICT, "不能修改自己的账号状态");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ResultCode.PARAM_INVALID, "用户状态不正确");
        }
        SysUser user = requireAccessibleUser(operatorUserId, targetUserId);
        List<String> roles =
                rolePermissionQueryService.findRoleCodesByUserId(targetUserId);
        if (status == 0
                && user.getStatus() != null
                && user.getStatus() == 1
                && roles.contains(RoleCode.COLLEGE_ADMIN.name())
                && userMapper.countActiveUsersWithRole(
                        RoleCode.COLLEGE_ADMIN.name()) <= 1) {
            throw new BizException(ResultCode.CONFLICT, "不能停用最后一个有效管理员");
        }

        int updated = userMapper.updateStatus(targetUserId, status);
        if (updated != 1) {
            throw new BizException(ResultCode.CONFLICT, "用户状态更新失败");
        }
        int revokedSessions = 0;
        if (status == 0) {
            revokedSessions = tokenSessionService.revokeAllByUserId(
                    targetUserId,
                    "USER_DISABLED",
                    operatorUserId,
                    ipAddress,
                    userAgent);
        }
        auditService.record(
                operatorUserId,
                status == 0 ? "USER_DISABLED" : "USER_ENABLED",
                "USER",
                targetUserId,
                Map.of("revokedSessionCount", revokedSessions),
                ipAddress,
                userAgent);
    }

    @Override
    @Transactional
    public PasswordResetResultView resetPassword(
            Long operatorUserId,
            Long targetUserId,
            String ipAddress,
            String userAgent) {
        if (operatorUserId.equals(targetUserId)) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "请使用个人修改密码功能修改自己的密码");
        }
        SysUser user = requireAccessibleUser(operatorUserId, targetUserId);
        String temporaryPassword = generateTemporaryPassword();
        String passwordHash = passwordService.encode(temporaryPassword);
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        int updated = userMapper.resetPassword(targetUserId, passwordHash, now);
        if (updated != 1) {
            throw new BizException(ResultCode.CONFLICT, "密码重置失败");
        }
        int revokedSessions = tokenSessionService.revokeAllByUserId(
                targetUserId,
                "ADMIN_PASSWORD_RESET",
                operatorUserId,
                ipAddress,
                userAgent);
        auditService.record(
                operatorUserId,
                "USER_PASSWORD_RESET",
                "USER",
                targetUserId,
                Map.of(
                        "mustChange", true,
                        "revokedSessionCount", revokedSessions),
                ipAddress,
                userAgent);
        return new PasswordResetResultView(
                user.getId(),
                temporaryPassword,
                true,
                revokedSessions);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<LoginLogView> loginLogs(
            Long operatorUserId,
            Long targetUserId,
            UserLogPageQuery query) {
        requireAccessibleUser(operatorUserId, targetUserId);
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();
        IPage<AuthLoginLog> page = loginLogMapper.selectPageByUserId(
                new Page<>(pageNumber, pageSize), targetUserId);
        return new PageResult<>(
                page.getRecords().stream()
                        .map(log -> new LoginLogView(
                                log.getId(),
                                log.getUserId(),
                                log.getResult(),
                                log.getFailureReason(),
                                log.getIpAddress(),
                                log.getUserAgent(),
                                log.getCreatedAt()))
                        .toList(),
                page.getTotal(),
                page.getCurrent(),
                page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<OperationLogView> operationLogs(
            Long operatorUserId,
            Long targetUserId,
            UserLogPageQuery query) {
        requireAccessibleUser(operatorUserId, targetUserId);
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();
        IPage<AuthOperationLog> page = operationLogMapper.selectPageForUser(
                new Page<>(pageNumber, pageSize), targetUserId);
        return new PageResult<>(
                page.getRecords().stream()
                        .map(log -> new OperationLogView(
                                log.getId(),
                                log.getOperatorUserId(),
                                log.getOperationType(),
                                log.getTargetType(),
                                log.getTargetId(),
                                log.getDetailJson(),
                                log.getIpAddress(),
                                log.getUserAgent(),
                                log.getCreatedAt()))
                        .toList(),
                page.getTotal(),
                page.getCurrent(),
                page.getSize());
    }

    private SysUser requireAccessibleUser(Long operatorUserId, Long targetUserId) {
        if (targetUserId == null || targetUserId <= 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "用户 ID 不正确");
        }
        SysUser user = userMapper.selectById(targetUserId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (!isCollegeAdmin(operatorUserId)
                && !dataScopeService.canAccessUser(operatorUserId, targetUserId)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权访问该用户");
        }
        return user;
    }

    private boolean isCollegeAdmin(Long userId) {
        return rolePermissionQueryService.findRoleCodesByUserId(userId)
                .contains(RoleCode.COLLEGE_ADMIN.name());
    }

    private UserDetailView toDetailView(
            SysUser user,
            List<RoleSummaryView> roles,
            StudentProfile profile) {
        StudentProfileDetailView profileView = toStudentProfileView(profile);
        DataScopeSnapshot targetScope = dataScopeService.resolve(user.getId());
        Long studentCollegeId = null;
        if (profile != null && profile.getClassId() != null) {
            OrgClass classRow = orgClassMapper.selectById(profile.getClassId());
            if (classRow != null) {
                studentCollegeId = classRow.getCollegeId();
            }
        }
        UserDataScopeView scopeView = new UserDataScopeView(
                profile == null ? null : profile.getClassId(),
                studentCollegeId,
                targetScope.managedClassIds().stream().sorted().toList(),
                targetScope.managedCollegeIds().stream().sorted().toList(),
                targetScope.companyIds().stream().sorted().toList());
        return new UserDetailView(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getPhone(),
                user.getEmail(),
                user.getEmailVerifiedAt(),
                user.getStatus(),
                Integer.valueOf(1).equals(user.getMustChangePassword()),
                user.getCreatedAt(),
                roles,
                profileView,
                scopeView);
    }

    private Map<Long, List<RoleSummaryView>> rolesForUsers(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<SysUserRole> links = userRoleMapper.selectByUserIds(userIds);
        Set<Long> roleIds = links.stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, SysRole> rolesById = roleIds.isEmpty()
                ? Map.of()
                : roleMapper.selectByIds(roleIds).stream()
                        .collect(Collectors.toMap(
                                SysRole::getId,
                                Function.identity(),
                                (left, right) -> left,
                                LinkedHashMap::new));
        Map<Long, List<RoleSummaryView>> result = new HashMap<>();
        links.forEach(link -> {
            SysRole role = rolesById.get(link.getRoleId());
            if (role != null && Integer.valueOf(1).equals(role.getStatus())) {
                result.computeIfAbsent(link.getUserId(), ignored -> new ArrayList<>())
                        .add(toRoleView(role));
            }
        });
        return result;
    }

    private RoleSummaryView toRoleView(SysRole role) {
        return new RoleSummaryView(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName());
    }

    private boolean hasRole(List<RoleSummaryView> roles, RoleCode roleCode) {
        return roles.stream()
                .anyMatch(role -> roleCode.name().equals(role.roleCode()));
    }

    private boolean hasStudentProfileFields(AdminUserUpdateRequest request) {
        return StringUtils.hasText(request.studentNo())
                || request.classId() != null
                || StringUtils.hasText(request.education())
                || request.graduationYear() != null
                || StringUtils.hasText(request.skills())
                || StringUtils.hasText(request.jobIntention());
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

    private String generateTemporaryPassword() {
        byte[] bytes = new byte[18];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
