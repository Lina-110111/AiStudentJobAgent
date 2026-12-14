package com.campus.jobagent.modules.auth.mail;

import com.campus.jobagent.modules.auth.config.AuthServiceConfig;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.exception.EmailDeliveryUnavailableException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.env.MockEnvironment;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SmtpEmailCodeSenderTest {

    @Test
    void sendsExpectedChineseRegistrationEmail() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SmtpEmailCodeSender sender =
                new SmtpEmailCodeSender(mailSender, "sender@example.com");
        EmailCodeMessage message = new EmailCodeMessage(
                "student@example.com",
                EmailCodePurpose.REGISTER,
                "123456",
                LocalDateTime.now().plusMinutes(5));

        sender.send(message);

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage mail = captor.getValue();
        assertEquals("sender@example.com", mail.getFrom());
        assertArrayEquals(
                new String[]{"student@example.com"},
                mail.getTo());
        assertEquals("AI大学生就业服务智能体 - 邮箱验证码", mail.getSubject());
        assertTrue(mail.getText().contains("注册账号"));
        assertTrue(mail.getText().contains("123456"));
        assertTrue(mail.getText().contains("5 分钟"));
        assertTrue(mail.getText().contains("请勿向他人泄露"));
    }

    @Test
    void convertsMailExceptionToSafeUnavailableException() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SmtpEmailCodeSender sender =
                new SmtpEmailCodeSender(mailSender, "sender@example.com");
        MailException mailException =
                new MailException("SMTP refused test-auth-code 123456") {
                };
        doThrow(mailException).when(mailSender).send(any(SimpleMailMessage.class));

        EmailDeliveryUnavailableException exception = assertThrows(
                EmailDeliveryUnavailableException.class,
                () -> sender.send(new EmailCodeMessage(
                        "student@example.com",
                        EmailCodePurpose.REGISTER,
                        "123456",
                        LocalDateTime.now().plusMinutes(5))));

        assertEquals("邮件发送服务暂不可用", exception.getMessage());
        assertFalse(exception.getMessage().contains("test-auth-code"));
        assertFalse(exception.getMessage().contains("123456"));
    }

    @Test
    void createsSmtpSenderWhenMailConfigurationIsComplete() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MockEnvironment environment = new MockEnvironment()
                .withProperty("app.mail.enabled", "true")
                .withProperty("spring.mail.username", "sender@example.com")
                .withProperty("spring.mail.password", "test-auth-code");

        EmailCodeSender sender = new AuthServiceConfig()
                .emailCodeSender(mailSender, environment);

        assertInstanceOf(SmtpEmailCodeSender.class, sender);
    }

    @Test
    void createsDisabledSenderWhenCredentialsAreMissing() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MockEnvironment environment = new MockEnvironment()
                .withProperty("app.mail.enabled", "true")
                .withProperty("spring.mail.username", "sender@example.com");

        EmailCodeSender sender = new AuthServiceConfig()
                .emailCodeSender(mailSender, environment);

        assertInstanceOf(DisabledEmailCodeSender.class, sender);
    }

    @Test
    void springContextAlwaysContainsExactlyOneEmailSender() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(
                        AuthServiceConfig.class,
                        MailSenderTestConfiguration.class);

        runner.withPropertyValues(
                        "app.mail.enabled=true",
                        "spring.mail.username=sender@example.com",
                        "spring.mail.password=test-auth-code")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(EmailCodeSender.class).size());
                    assertInstanceOf(
                            SmtpEmailCodeSender.class,
                            context.getBean(EmailCodeSender.class));
                });

        runner.withPropertyValues("app.mail.enabled=true")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(EmailCodeSender.class).size());
                    assertInstanceOf(
                            DisabledEmailCodeSender.class,
                            context.getBean(EmailCodeSender.class));
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class MailSenderTestConfiguration {

        @Bean
        JavaMailSender javaMailSender() {
            return mock(JavaMailSender.class);
        }
    }
}
