package com.campus.jobagent.common.redis.auth;

/**
 * 图形验证码凭证（Redis 存储）。答案仅保留 HMAC 哈希，尝试次数与一次性消费状态随 Redis TTL 自动过期。
 */
public class CaptchaCredential {

    private String challengeId;
    private String type;
    private String scene;
    private String answerHash;
    private int attemptCount;
    private int maxAttempts;
    private long expiresAtEpochMillis;
    private boolean consumed;

    public CaptchaCredential() {
    }

    public CaptchaCredential(String challengeId, String type, String scene, String answerHash,
                             int attemptCount, int maxAttempts, long expiresAtEpochMillis, boolean consumed) {
        this.challengeId = challengeId;
        this.type = type;
        this.scene = scene;
        this.answerHash = answerHash;
        this.attemptCount = attemptCount;
        this.maxAttempts = maxAttempts;
        this.expiresAtEpochMillis = expiresAtEpochMillis;
        this.consumed = consumed;
    }

    public String getChallengeId() {
        return challengeId;
    }

    public void setChallengeId(String challengeId) {
        this.challengeId = challengeId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getScene() {
        return scene;
    }

    public void setScene(String scene) {
        this.scene = scene;
    }

    public String getAnswerHash() {
        return answerHash;
    }

    public void setAnswerHash(String answerHash) {
        this.answerHash = answerHash;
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
