package com.campus.jobagent.modules.auth.config;

import com.campus.jobagent.modules.auth.mail.DisabledEmailCodeSender;
import com.campus.jobagent.modules.auth.mail.EmailCodeSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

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
    @ConditionalOnMissingBean(EmailCodeSender.class)
    public EmailCodeSender disabledEmailCodeSender() {
        return new DisabledEmailCodeSender();
    }
}
