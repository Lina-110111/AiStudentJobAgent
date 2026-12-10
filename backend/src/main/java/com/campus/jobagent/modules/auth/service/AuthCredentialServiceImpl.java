package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.vo.AuthCredentials;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Optional;

@Service
public class AuthCredentialServiceImpl implements AuthCredentialService {

    private final SysUserMapper userMapper;

    public AuthCredentialServiceImpl(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AuthCredentials> findByLoginAccount(String account) {
        if (!StringUtils.hasText(account) || account.length() > 100) {
            return Optional.empty();
        }
        return Optional.ofNullable(userMapper.findByLoginAccount(account.trim()))
                .map(this::toCredentials);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AuthCredentials> findById(Long userId) {
        if (userId == null || userId <= 0) {
            return Optional.empty();
        }
        return Optional.ofNullable(userMapper.selectById(userId))
                .map(this::toCredentials);
    }

    private AuthCredentials toCredentials(SysUser user) {
        return new AuthCredentials(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getRealName(),
                user.getEmail(),
                user.getEmailVerifiedAt(),
                user.getStatus(),
                Integer.valueOf(1).equals(user.getMustChangePassword()));
    }
}
