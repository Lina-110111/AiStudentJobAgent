package com.campus.jobagent.modules.audit.vo;

import java.time.LocalDateTime;

/**
 * 登录日志列表行（成员2：文件安全与日志）。
 *
 * <p>数据源是 auth 模块的 {@code auth_login_log}：登录成功、登录失败（含失败原因）
 * 都会落一条。表里只存账号的 HMAC 摘要（不存明文账号），所以列表里的账号、姓名
 * 由 SQL 关联 {@code sys_user} 得到；账号不存在导致的失败行没有 userId，前端显示"未知账号"。
 */
public class LoginLogRow {

    private Long id;
    private Long userId;
    private String username;
    private String realName;
    /** SUCCESS / FAILURE */
    private String result;
    /** 失败原因枚举名，如 INVALID_CREDENTIALS、ACCOUNT_LOCKED */
    private String failureReason;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
