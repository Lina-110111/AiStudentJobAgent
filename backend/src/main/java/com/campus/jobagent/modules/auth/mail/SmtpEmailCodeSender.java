package com.campus.jobagent.modules.auth.mail;

import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.exception.EmailDeliveryUnavailableException;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

public class SmtpEmailCodeSender implements EmailCodeSender {

    private static final String SUBJECT = "AI大学生就业服务智能体 - 邮箱验证码";

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpEmailCodeSender(JavaMailSender mailSender, String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void send(EmailCodeMessage message) {
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(fromAddress);
            mail.setTo(message.email());
            mail.setSubject(SUBJECT);
            mail.setText(buildContent(message));
            mailSender.send(mail);         //调用 SMTP 发送
        } catch (MailException exception) {
            throw new EmailDeliveryUnavailableException("邮件发送服务暂不可用");
        }
    }

    private String buildContent(EmailCodeMessage message) {   //生成验证码邮件文案
        String purpose = switch (message.purpose()) {
            case REGISTER -> "注册账号";
            case PASSWORD_RESET -> "重置密码";
            case ACCOUNT_ACTIVATION -> "激活账号";
        };
        return """
                您好：

                您正在使用 AI 大学生就业服务智能体进行%s。
                验证码：%s

                验证码有效期为 5 分钟，请勿向他人泄露。
                如果不是您本人操作，请忽略本邮件。

                AI 大学生就业服务智能体
                """.formatted(purpose, message.code());
    }
}
