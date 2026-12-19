package com.campus.jobagent.common.api;

public enum ResultCode {
    SUCCESS(200, "success"),
    PARAM_INVALID(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录凭证无效"),
    FORBIDDEN(403, "无权访问"),
    NOT_FOUND(404, "请求资源不存在"),
    CONFLICT(409, "数据状态冲突"),
    RATE_LIMITED(429, "请求过于频繁，请稍后再试"),
    SYSTEM_ERROR(500, "服务器内部错误");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
