package com.campus.jobagent.modules.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

/**
 * 密码哈希服务：系统口令只存 BCrypt 哈希，绝不明文落库。
 *
 * <p>BCrypt 的关键特性：</p>
 * <ul>
 *   <li>慢哈希：内置计算代价（本项目 cost=12），提高暴力破解成本；</li>
 *   <li>随机盐：每次 encode 自动生成新盐，同一密码两次哈希结果不同，彩虹表失效；</li>
 *   <li>盐随哈希保存：盐和代价因子就编码在哈希字符串里，比对时自动取出，无需单独存盐。</li>
 * </ul>
 */
@Service
public class PasswordService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt 算法只取输入的前 72 字节，超长部分会被静默截断，必须主动限制 */
    private static final int MAX_BCRYPT_BYTES = 72;

    private final PasswordEncoder passwordEncoder;

    public PasswordService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 对原始密码做哈希，用于注册、改密、管理员重置密码。
     *
     * @param rawPassword 原始密码，至少 8 位、UTF-8 编码不超过 72 字节
     * @return BCrypt 哈希字符串（含算法标识、代价因子和随机盐）
     * @throws IllegalArgumentException 密码为空、过短或超长时抛出
     */
    public String encode(String rawPassword) {
        validatePassword(rawPassword);
        return passwordEncoder.encode(rawPassword);
    }

    /**
     * 校验原始密码与库中哈希是否匹配，用于登录和修改密码时验证旧密码。
     *
     * <p>比对时由 BCrypt 从哈希中取出盐和代价因子重新计算，无需额外查询盐。</p>
     *
     * @param rawPassword  用户提交的原始密码
     * @param passwordHash 数据库中的 BCrypt 哈希
     * @return 匹配返回 true；任一入参为空或超长直接返回 false，不参与计算
     */
    public boolean matches(String rawPassword, String passwordHash) {
        if (!StringUtils.hasText(rawPassword)
                || !StringUtils.hasText(passwordHash)
                || rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, passwordHash);
    }

    /**
     * 写入新密码前的统一校验。
     *
     * @param rawPassword 原始密码
     * @throws IllegalArgumentException 为空、少于 8 位或超过 72 字节时抛出
     */
    private void validatePassword(String rawPassword) {
        if (!StringUtils.hasText(rawPassword)) {
            throw new IllegalArgumentException("密码不能为空");
        }
        if (rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("密码长度不能少于 8 位");
        }
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            throw new IllegalArgumentException("密码 UTF-8 长度不能超过 72 字节");
        }
    }
}
