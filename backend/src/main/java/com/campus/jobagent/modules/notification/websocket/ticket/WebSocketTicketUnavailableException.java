package com.campus.jobagent.modules.notification.websocket.ticket;

/** 安全票据存储不可用。调用方必须拒绝签发或握手，不能回退为仅验证 JWT。 */
public class WebSocketTicketUnavailableException extends RuntimeException {

    public WebSocketTicketUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
