package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.dto.RegisterCommand;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.vo.RegisterResultView;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.mapper.SysUserRoleMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class StudentRegistrationServiceImpl implements StudentRegistrationService {

    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9_]{4,50}$");

    private final CaptchaService captchaService;
    private final EmailCodeService emailCodeService;
    private final PasswordService passwordService;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final StudentProfileMapper studentProfileMapper;
    private final Clock clock;

    public StudentRegistrationServiceImpl(
            CaptchaService captchaService,
            EmailCodeService emailCodeService,
            PasswordService passwordService,
            SysUserMapper userMapper,
            SysRoleMapper roleMapper,
            SysUserRoleMapper userRoleMapper,
            StudentProfileMapper studentProfileMapper,
            @Qualifier("authClock") Clock clock) {
        this.captchaService = captchaService;
        this.emailCodeService = emailCodeService;
        this.passwordService = passwordService;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.studentProfileMapper = studentProfileMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RegisterResultView register(RegisterCommand command) {
        validateCommand(command);
        String username = command.username().trim();
        String email = command.email().trim().toLowerCase(Locale.ROOT);
        String realName = command.realName().trim();
        String studentNo = command.studentNo().trim();
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);

        captchaService.verify(
                command.captchaChallengeId(),
                CaptchaScene.REGISTER,
                command.captchaAnswer());
        emailCodeService.verify(
                email,
                EmailCodePurpose.REGISTER,
                command.emailCode());

        if (userMapper.countByEmail(email) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该邮箱已被注册");
        }
        if (userMapper.countByUsername(username) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该用户名已被占用");
        }

        String passwordHash;       //明文变哈希
        try {
            passwordHash = passwordService.encode(command.password());   //从password()
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, exception.getMessage());
        }

        try {
            SysUser user = new SysUser();
            user.setUsername(username);
            user.setPasswordHash(passwordHash);
            user.setPasswordUpdatedAt(now);
            user.setRealName(realName);
            user.setPhone(trimToNull(command.phone()));
            user.setEmail(email);
            user.setEmailVerifiedAt(now);
            user.setStatus(1);
            user.setMustChangePassword(0);
            userMapper.insert(user);

            SysRole studentRole =
                    roleMapper.findEnabledByRoleCode(RoleCode.STUDENT.name());
            if (studentRole == null) {
                throw new IllegalStateException("学生角色未初始化");
            }

            SysUserRole userRole = new SysUserRole();
            userRole.setUserId(user.getId());
            userRole.setRoleId(studentRole.getId());
            userRole.setCreatedAt(now);
            userRoleMapper.insert(userRole);

            StudentProfile profile = new StudentProfile();
            profile.setUserId(user.getId());
            profile.setStudentNo(studentNo);
            profile.setClassId(command.classId());
            profile.setEducation(trimToNull(command.education()));
            profile.setGraduationYear(command.graduationYear());
            profile.setSkills(trimToNull(command.skills()));
            profile.setJobIntention(trimToNull(command.jobIntention()));
            studentProfileMapper.insert(profile);

            return new RegisterResultView(
                    user.getId(),
                    username,
                    email,
                    List.of(RoleCode.STUDENT.name()),
                    true);
        } catch (DataIntegrityViolationException exception) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "用户名、邮箱或学号已被占用，请更换后重试");
        }
    }

    private void validateCommand(RegisterCommand command) {
        if (command == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "注册信息不能为空");
        }
        if (!StringUtils.hasText(command.username())
                || !USERNAME_PATTERN.matcher(command.username().trim()).matches()) {
            throw new BizException(
                    ResultCode.PARAM_INVALID,
                    "用户名需为 4-50 位字母、数字或下划线");
        }
        if (!StringUtils.hasText(command.password())) {
            throw new BizException(ResultCode.PARAM_INVALID, "密码不能为空");
        }
        if (!StringUtils.hasText(command.realName())
                || command.realName().trim().length() > 50) {
            throw new BizException(ResultCode.PARAM_INVALID, "姓名不能为空且不能超过 50 字");
        }
        if (!StringUtils.hasText(command.email())
                || command.email().trim().length() > 100) {
            throw new BizException(ResultCode.PARAM_INVALID, "邮箱不能为空且不能超过 100 字");
        }
        if (!StringUtils.hasText(command.emailCode())
                || !StringUtils.hasText(command.captchaChallengeId())
                || !StringUtils.hasText(command.captchaAnswer())) {
            throw new BizException(ResultCode.PARAM_INVALID, "邮箱验证码或图形验证码不能为空");
        }
        if (!StringUtils.hasText(command.studentNo())
                || command.studentNo().trim().length() > 50) {
            throw new BizException(ResultCode.PARAM_INVALID, "学号不能为空且不能超过 50 字");
        }
        if (command.classId() == null || command.classId() <= 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "班级不能为空");
        }
        if (command.graduationYear() != null
                && (command.graduationYear() < 2000 || command.graduationYear() > 2100)) {
            throw new BizException(ResultCode.PARAM_INVALID, "毕业年份不正确");
        }
        if (tooLong(command.phone(), 20)
                || tooLong(command.education(), 50)
                || tooLong(command.skills(), 5000)
                || tooLong(command.jobIntention(), 5000)) {
            throw new BizException(ResultCode.PARAM_INVALID, "注册资料字段长度超过限制");
        }
    }

    private boolean tooLong(String value, int maxLength) {
        return value != null && value.trim().length() > maxLength;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
