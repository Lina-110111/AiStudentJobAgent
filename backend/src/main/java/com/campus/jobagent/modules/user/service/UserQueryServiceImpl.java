package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Optional;

@Service
public class UserQueryServiceImpl implements UserQueryService {

    private final SysUserMapper userMapper;

    public UserQueryServiceImpl(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserAccountView> findByLoginAccount(String account) {
        if (!StringUtils.hasText(account) || account.length() > 100) {
            return Optional.empty();
        }
        return Optional.ofNullable(userMapper.findByLoginAccount(account.trim()))
                .map(this::toView);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserAccountView> findByEmail(String email) {
        if (!StringUtils.hasText(email) || email.length() > 100) {
            return Optional.empty();
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return Optional.ofNullable(userMapper.findByEmail(normalized))
                .map(this::toView);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserAccountView> findById(Long userId) {
        if (userId == null || userId <= 0) {
            return Optional.empty();
        }
        return Optional.ofNullable(userMapper.selectById(userId))
                .map(this::toView);
    }

    private UserAccountView toView(SysUser user) {
        return new UserAccountView(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getPhone(),
                user.getEmail(),
                user.getEmailVerifiedAt(),
                user.getStatus(),
                Integer.valueOf(1).equals(user.getMustChangePassword()));
    }
}
