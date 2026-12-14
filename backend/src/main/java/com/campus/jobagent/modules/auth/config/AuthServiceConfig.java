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

@Configuration
@EnableConfigurationProperties(AuthSecurityProperties.class)
public class AuthServiceConfig {

    public static final int BCRYPT_STRENGTH = 12;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    @Bean(name = "authClock")
    public Clock authClock() {
        return Clock.systemDefaultZone();
    }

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
