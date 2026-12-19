package com.campus.jobagent.common.redis.auth;

/**
 * 邮箱验证码凭证（Redis 存储）。验证码仅保留 HMAC 哈希，尝试次数与一次性消费状态随 Redis TTL 自动过期。
 */
public class EmailCodeCredential {

    private String emailHash;
    private Long userId;
    private String purpose;
    private String codeHash;
    private int attemptCount;
    private int maxAttempts;
    private long sentAtEpochMillis;
    private long expiresAtEpochMillis;
    private boolean consumed;

    public EmailCodeCredential() {
    }

    public EmailCodeCredential(String emailHash, Long userId, String purpose, String codeHash,
                               int attemptCount, int maxAttempts, long sentAtEpochMillis,
                               long expiresAtEpochMillis, boolean consumed) {
        this.emailHash = emailHash;
        this.userId = userId;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.attemptCount = attemptCount;
        this.maxAttempts = maxAttempts;
        this.sentAtEpochMillis = sentAtEpochMillis;
        this.expiresAtEpochMillis = expiresAtEpochMillis;
        this.consumed = consumed;
    }

    public String getEmailHash() {
        return emailHash;
    }

    public void setEmailHash(String emailHash) {
        this.emailHash = emailHash;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public void setCodeHash(String codeHash) {
        this.codeHash = codeHash;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public long getSentAtEpochMillis() {
        return sentAtEpochMillis;
    }

    public void setSentAtEpochMillis(long sentAtEpochMillis) {
        this.sentAtEpochMillis = sentAtEpochMillis;
    }

    public long getExpiresAtEpochMillis() {
        return expiresAtEpochMillis;
    }

    public void setExpiresAtEpochMillis(long expiresAtEpochMillis) {
        this.expiresAtEpochMillis = expiresAtEpochMillis;
    }

    public boolean isConsumed() {
        return consumed;
    }

    public void setConsumed(boolean consumed) {
        this.consumed = consumed;
    }
}
