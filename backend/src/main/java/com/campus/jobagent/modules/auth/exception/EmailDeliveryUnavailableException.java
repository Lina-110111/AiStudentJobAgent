package com.campus.jobagent.modules.auth.exception;

public class EmailDeliveryUnavailableException extends RuntimeException {

    public EmailDeliveryUnavailableException(String message) {
        super(message);
    }
}
