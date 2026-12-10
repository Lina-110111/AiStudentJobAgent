package com.campus.jobagent.modules.auth.mail;

public interface EmailCodeSender {

    void send(EmailCodeMessage message);
}
