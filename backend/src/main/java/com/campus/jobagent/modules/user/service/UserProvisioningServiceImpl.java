package com.campus.jobagent.modules.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.auth.service.PasswordService;
import com.campus.jobagent.modules.user.dto.InvitationAcceptRequest;
import com.campus.jobagent.modules.user.dto.NonStudentUserRequest;
import com.campus.jobagent.modules.user.dto.UserDataScopeUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserRoleAssignRequest;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.entity.SysUserInvitation;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.mapper.SysUserRoleMapper;
import com.campus.jobagent.modules.user.mapper.UserAdministrationMapper;
import com.campus.jobagent.modules.user.mapper.UserInvitationMapper;
import com.campus.jobagent.modules.user.mapper.projection.ScopeOptionRow;
import com.campus.jobagent.modules.user.vo.AdminUserCreatedView;
import com.campus.jobagent.modules.user.vo.InvitationAcceptView;
import com.campus.jobagent.modules.user.vo.ScopeOptionView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserInvitationView;
import com.campus.jobagent.modules.user.vo.UserScopeOptionsView;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class UserProvisioningServiceImpl implements UserProvisioningService {

    private static final long INVITATION_HOURS = 72L;
    private static final Set<String> NON_STUDENT_ROLES = Set.of(
            RoleCode.COUNSELOR.name(), RoleCode.HR.name(), RoleCode.COLLEGE_ADMIN.name());

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final UserAdministrationMapper administrationMapper;
    private final UserInvitationMapper invitationMapper;
    private final RolePermissionQueryService rolePermissionQueryService;
    private final UserAdminService userAdminService;
    private final PasswordService passwordService;
    private final HmacSha256Service hmacSha256Service;
    private final AuthAuditService auditService;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public UserProvisioningServiceImpl(
            SysUserMapper userMapper,
            SysRoleMapper roleMapper,
            SysUserRoleMapper userRoleMapper,
            UserAdministrationMapper administrationMapper,
            UserInvitationMapper invitationMapper,
            RolePermissionQueryService rolePermissionQueryService,
            UserAdminService userAdminService,
            PasswordService passwordService,
            HmacSha256Service hmacSha256Service,
            AuthAuditService auditService,
            @Qualifier("authClock") Clock clock) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.administrationMapper = administrationMapper;
        this.invitationMapper = invitationMapper;
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.userAdminService = userAdminService;
        this.passwordService = passwordService;
        this.hmacSha256Service = hmacSha256Service;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AdminUserCreatedView createNonStudentUser(
            NonStudentUserRequest request,
            Long operatorUserId,
            String ipAddress,
            String userAgent) {
        List<SysRole> roles = resolveRoles(request.roleCodes(), false);
        String temporaryPassword = randomToken(18);
        SysUser user = createUser(request, roles, true, temporaryPassword);
        assignRoleRows(user.getId(), roles);
        auditService.record(
                operatorUserId, "USER_CREATED", "USER", user.getId(),
                Map.of("username", user.getUsername(),
                        "roleCodes", roleCodes(roles),
                        "mustChangePassword", true),
                ipAddress, userAgent);
        return new AdminUserCreatedView(
                user.getId(), user.getUsername(), roleCodes(roles), temporaryPassword, true);
    }

    @Override
    @Transactional
    public UserInvitationView inviteNonStudentUser(
            NonStudentUserRequest request,
            Long operatorUserId,
            String ipAddress,
            String userAgent) {
        List<SysRole> roles = resolveRoles(request.roleCodes(), false);
        String unusablePassword = randomToken(24);
        SysUser user = createUser(request, roles, false, unusablePassword);
        assignRoleRows(user.getId(), roles);

        String rawToken = randomToken(32);
        LocalDateTime now = now();
        SysUserInvitation invitation = new SysUserInvitation();
        invitation.setUserId(user.getId());
        invitation.setTokenHash(hmacSha256Service.hash(rawToken));
        invitation.setStatus("ACTIVE");
        invitation.setExpiresAt(now.plusHours(INVITATION_HOURS));
        invitation.setCreatedBy(operatorUserId);
        invitationMapper.insert(invitation);

        auditService.record(
                operatorUserId, "USER_INVITED", "USER", user.getId(),
                Map.of("username", user.getUsername(),
                        "roleCodes", roleCodes(roles),
                        "expiresAt", invitation.getExpiresAt()),
                ipAddress, userAgent);
        return new UserInvitationView(
                user.getId(), user.getUsername(), roleCodes(roles),
                rawToken, invitation.getExpiresAt());
    }

    @Override
    @Transactional
    public InvitationAcceptView acceptInvitation(
            InvitationAcceptRequest request,
            String ipAddress,
            String userAgent) {
        String token = request.token().trim();
        SysUserInvitation invitation =
                invitationMapper.selectForUpdateByTokenHash(hmacSha256Service.hash(token));
        LocalDateTime now = now();
        if (invitation == null || !"ACTIVE".equals(invitation.getStatus())
                || invitation.getExpiresAt() == null
                || invitation.getExpiresAt().isBefore(now)) {
            throw new BizException(ResultCode.PARAM_INVALID, "邀请无效、已使用或已过期");
        }
        SysUser user = userMapper.selectById(invitation.getUserId());
        if (user == null || !Integer.valueOf(0).equals(user.getStatus())) {
            throw new BizException(ResultCode.CONFLICT, "邀请账号状态异常");
        }
        String passwordHash;
        try {
            passwordHash = passwordService.encode(request.newPassword());
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, exception.getMessage());
        }
        if (userMapper.activateInvitedUser(user.getId(), passwordHash, now) != 1) {
            throw new BizException(ResultCode.CONFLICT, "邀请账号激活失败");
        }
        if (invitationMapper.markUsed(invitation.getId(), now) != 1) {
            throw new BizException(ResultCode.CONFLICT, "邀请已被使用");
        }
        List<String> roles = rolePermissionQueryService.findRoleCodesByUserId(user.getId());
        auditService.record(
                user.getId(), "USER_INVITATION_ACCEPTED", "USER", user.getId(),
                Map.of("username", user.getUsername()), ipAddress, userAgent);
        return new InvitationAcceptView(user.getId(), user.getUsername(), 1, roles);
    }

    @Override
    @Transactional
    public UserDetailView assignRoles(
            Long operatorUserId,
            Long targetUserId,
            UserRoleAssignRequest request,
            String ipAddress,
            String userAgent) {
        if (operatorUserId.equals(targetUserId)) {
            throw new BizException(ResultCode.CONFLICT, "不能修改自己的角色，避免管理员失去授权能力");
        }
        SysUser user = requireUser(targetUserId);
        List<SysRole> roles = resolveRoles(request.roleCodes(), true);
        List<String> currentRoles =
                rolePermissionQueryService.findRoleCodesByUserId(targetUserId);
        List<String> targetCodes = roleCodes(roles);
        if (currentRoles.contains(RoleCode.COLLEGE_ADMIN.name())
                && !targetCodes.contains(RoleCode.COLLEGE_ADMIN.name())
                && Integer.valueOf(1).equals(user.getStatus())
                && userMapper.countActiveUsersWithRole(RoleCode.COLLEGE_ADMIN.name()) <= 1) {
            throw new BizException(ResultCode.CONFLICT, "不能移除最后一个有效管理员的管理角色");
        }
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery()
                .eq(SysUserRole::getUserId, targetUserId));
        assignRoleRows(targetUserId, roles);
        auditService.record(
                operatorUserId, "USER_ROLES_ASSIGNED", "USER", targetUserId,
                Map.of("before", currentRoles, "after", targetCodes),
                ipAddress, userAgent);
        return userAdminService.detail(operatorUserId, targetUserId);
    }

    @Override
    @Transactional
    public UserDetailView updateDataScope(
            Long operatorUserId,
            Long targetUserId,
            UserDataScopeUpdateRequest request,
            String ipAddress,
            String userAgent) {
        requireUser(targetUserId);
        List<String> roles =
                rolePermissionQueryService.findRoleCodesByUserId(targetUserId);
        Set<Long> classIds = normalizeIds(request.managedClassIds());
        Set<Long> collegeIds = normalizeIds(request.managedCollegeIds());
        Set<Long> companyIds = normalizeIds(request.companyIds());

        Set<Long> validClasses = optionIds(administrationMapper.selectClassOptions());
        Set<Long> validColleges = optionIds(administrationMapper.selectCollegeOptions());
        Set<Long> validCompanies = optionIds(administrationMapper.selectCompanyOptions());
        validateScope(RoleCode.COUNSELOR.name(), roles, classIds, validClasses, "管理班级");
        validateScope(RoleCode.COLLEGE_ADMIN.name(), roles, collegeIds, validColleges, "授权院系");
        validateScope(RoleCode.HR.name(), roles, companyIds, validCompanies, "所属企业");

        administrationMapper.deleteCounselorClasses(targetUserId);
        administrationMapper.deleteCollegeScopes(targetUserId);
        administrationMapper.deleteCompanyUsers(targetUserId);
        classIds.forEach(id -> administrationMapper.insertCounselorClass(targetUserId, id));
        collegeIds.forEach(id -> administrationMapper.insertCollegeScope(targetUserId, id));
        companyIds.forEach(id -> administrationMapper.insertCompanyUser(targetUserId, id));

        auditService.record(
                operatorUserId, "USER_DATA_SCOPE_UPDATED", "USER", targetUserId,
                Map.of("managedClassIds", classIds,
                        "managedCollegeIds", collegeIds,
                        "companyIds", companyIds),
                ipAddress, userAgent);
        return userAdminService.detail(operatorUserId, targetUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public UserScopeOptionsView scopeOptions() {
        return new UserScopeOptionsView(
                toOptions(administrationMapper.selectClassOptions()),
                toOptions(administrationMapper.selectCollegeOptions()),
                toOptions(administrationMapper.selectCompanyOptions()));
    }

    private SysUser createUser(
            NonStudentUserRequest request,
            List<SysRole> roles,
            boolean enabled,
            String rawPassword) {
        String username = request.username().trim();
        String email = trimToNull(request.email());
        if (userMapper.countByUsername(username) > 0) {
            throw new BizException(ResultCode.CONFLICT, "用户名已存在");
        }
        if (email != null && userMapper.countByEmail(email) > 0) {
            throw new BizException(ResultCode.CONFLICT, "邮箱已被使用");
        }
        String passwordHash;
        try {
            passwordHash = passwordService.encode(rawPassword);
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, exception.getMessage());
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setRealName(request.realName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setEmail(email);
        user.setPasswordHash(passwordHash);
        user.setPasswordUpdatedAt(now());
        user.setStatus(enabled ? 1 : 0);
        user.setMustChangePassword(enabled ? 1 : 0);
        try {
            userMapper.insert(user);
        } catch (DataIntegrityViolationException exception) {
            throw new BizException(ResultCode.CONFLICT, "用户名或邮箱已存在");
        }
        return user;
    }

    private void assignRoleRows(Long userId, List<SysRole> roles) {
        for (SysRole role : roles) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userId);
            relation.setRoleId(role.getId());
            userRoleMapper.insert(relation);
        }
    }

    private List<SysRole> resolveRoles(List<String> requestedCodes, boolean allowStudent) {
        if (requestedCodes == null || requestedCodes.isEmpty()) {
            throw new BizException(ResultCode.PARAM_INVALID, "至少分配一个角色");
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String raw : requestedCodes) {
            if (!StringUtils.hasText(raw)) {
                throw new BizException(ResultCode.PARAM_INVALID, "角色编码不能为空");
            }
            String code = raw.trim().toUpperCase();
            if (!codes.add(code)) {
                throw new BizException(ResultCode.PARAM_INVALID, "角色编码不能重复");
            }
            RoleCode parsed;
            try {
                parsed = RoleCode.valueOf(code);
            } catch (IllegalArgumentException exception) {
                throw new BizException(ResultCode.PARAM_INVALID, "角色编码不存在：" + code);
            }
            if (!allowStudent && !NON_STUDENT_ROLES.contains(parsed.name())) {
                throw new BizException(ResultCode.PARAM_INVALID, "该接口只能创建或邀请非学生用户");
            }
        }
        List<SysRole> roles = new ArrayList<>();
        for (String code : codes) {
            SysRole role = roleMapper.findEnabledByRoleCode(code);
            if (role == null) {
                throw new BizException(ResultCode.PARAM_INVALID, "角色不存在或已停用：" + code);
            }
            roles.add(role);
        }
        return roles;
    }

    private void validateScope(String requiredRole, List<String> roles,
                               Set<Long> requested, Set<Long> valid, String label) {
        boolean hasRole = roles.contains(requiredRole);
        if (!hasRole && !requested.isEmpty()) {
            throw new BizException(ResultCode.PARAM_INVALID, "当前用户未拥有对应角色，不能设置" + label);
        }
        if (!valid.containsAll(requested)) {
            throw new BizException(ResultCode.PARAM_INVALID, label + "包含不存在或已停用的数据");
        }
    }

    private Set<Long> normalizeIds(List<Long> ids) {
        return new LinkedHashSet<>(ids == null ? List.of() : ids);
    }

    private Set<Long> optionIds(List<ScopeOptionRow> rows) {
        return rows.stream().map(ScopeOptionRow::getId)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private List<ScopeOptionView> toOptions(List<ScopeOptionRow> rows) {
        return rows.stream().map(row -> new ScopeOptionView(row.getId(), row.getName())).toList();
    }

    private SysUser requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "用户 ID 不正确");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private List<String> roleCodes(List<SysRole> roles) {
        return roles.stream().map(SysRole::getRoleCode).toList();
    }

    private String randomToken(int bytes) {
        byte[] value = new byte[bytes];
        secureRandom.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
