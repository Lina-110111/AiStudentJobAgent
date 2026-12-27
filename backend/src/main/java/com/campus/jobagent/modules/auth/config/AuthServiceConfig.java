package com.campus.jobagent.modules.auth.config;

import com.campus.jobagent.modules.auth.mail.DisabledEmailCodeSender;
import com.campus.jobagent.modules.auth.mail.EmailCodeSender;
import com.campus.jobagent.modules.auth.mail.SmtpEmailCodeSender;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

import java.time.Clock;

/**
 * 认证模块的装配配置：密码编码器、统一时钟、邮件验证码发送器。
 */
@Configuration
@EnableConfigurationProperties(AuthSecurityProperties.class)
public class AuthServiceConfig {

    /**
     * BCrypt 计算代价（cost=12），即约 2^12 轮内部迭代。
     * 代价越高越抗暴力破解，但登录耗时也越长，12 是安全与体验的折中。
     */
    public static final int BCRYPT_STRENGTH = 12;

    /**
     * 全局唯一的密码编码器 Bean，注册、登录、改密都通过它完成哈希与比对。
     *
     * @return BCrypt 编码器，每次编码自动生成随机盐
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    /**
     * 认证模块统一时钟，便于在单元测试中控制「当前时间」，验证会话过期等逻辑。
     *
     * @return 系统默认时区时钟
     */
    @Bean(name = "authClock")
    public Clock authClock() {
        return Clock.systemDefaultZone();
    }

    /**
     * 按配置选择邮件发送器实现。
     *
     * <p>只有同时满足「启用邮件 + 配置了 SMTP 账号密码」才使用真实 SMTP 发送；
     * 否则降级为 DisabledEmailCodeSender，避免在未配置环境下伪造发送成功。</p>
     *
     * @param javaMailSender Spring 邮件发送器
     * @param environment    配置环境
     * @return 可用的邮件验证码发送器
     */
    @Bean
    public EmailCodeSender emailCodeSender(
            JavaMailSender javaMailSender,
            Environment environment) {
        boolean enabled = environment.getProperty(
                "app.mail.enabled", Boolean.class, true);
        String username = environment.getProperty("spring.mail.username");
        String password = environment.getProperty("spring.mail.password");
        if (enabled && StringUtils.hasText(username) && StringUtils.hasText(password)) {
            return new SmtpEmailCodeSender(javaMailSender, username.trim());
        }
        return new DisabledEmailCodeSender();
    }
}
