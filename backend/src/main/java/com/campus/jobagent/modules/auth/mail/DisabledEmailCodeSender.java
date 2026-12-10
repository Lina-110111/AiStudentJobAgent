package com.campus.jobagent.modules.auth.mail;

import com.campus.jobagent.modules.auth.exception.EmailDeliveryUnavailableException;

public class DisabledEmailCodeSender implements EmailCodeSender {

    @Override
    public void send(EmailCodeMessage message) {
        throw new EmailDeliveryUnavailableException("邮件发送通道尚未配置");
    }
}
