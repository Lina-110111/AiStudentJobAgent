package com.campus.jobagent.common.redis;

/**
 * 缓存与限流 key 规范，统一前缀与分段，避免不同业务 key 相互覆盖。
 */
public final class RedisCacheKeys {

    private static final String PREFIX = "jobagent:";

    private static final String DICT_RUNTIME = PREFIX + "dict:runtime:";
    private static final String DICT_ITEMS = PREFIX + "dict:items:";
    private static final String JOB_COMPANIES = PREFIX + "job:companies";
    private static final String RATE_LIMIT = PREFIX + "ratelimit:";
    private static final String CAPTCHA_CHALLENGE = PREFIX + "captcha:challenge:";
    private static final String EMAIL_CODE = PREFIX + "email:code:";

    private RedisCacheKeys() {
    }

    public static String dictRuntime(String dictCode) {
        return DICT_RUNTIME + normalize(dictCode);
    }

    public static String dictItems(String dictCode, boolean includeDisabled) {
        return DICT_ITEMS + normalize(dictCode) + ":" + includeDisabled;
    }

    public static String dictPrefix(String dictCode) {
        return DICT_RUNTIME + normalize(dictCode) + "*";
    }

    public static String dictItemsPrefix(String dictCode) {
        return DICT_ITEMS + normalize(dictCode) + "*";
    }

    public static String jobCompanies() {
        return JOB_COMPANIES;
    }

    public static String captchaChallenge(String challengeId) {
        return CAPTCHA_CHALLENGE + normalize(challengeId);
    }

    public static String emailCode(String emailHash, String purpose) {
        return EMAIL_CODE + normalize(emailHash) + ":" + normalize(purpose);
    }

    public static String rateLimit(String scope, String subject) {
        return RATE_LIMIT + scope + ":" + normalize(subject);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }
}
