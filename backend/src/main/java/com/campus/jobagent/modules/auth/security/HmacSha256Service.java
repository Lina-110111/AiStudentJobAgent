package com.campus.jobagent.modules.auth.security;

import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
public class HmacSha256Service {

    private static final String ALGORITHM = "HmacSHA256";
    private static final int MIN_SECRET_BYTES = 32;
    private static final int MAX_INPUT_CHARS = 4096;
    private static final int SHA_256_HEX_LENGTH = 64;

    private final SecretKeySpec secretKey;

    public HmacSha256Service(AuthSecurityProperties properties) {
        String secret = properties.getHmacSecret();
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException(
                    "缺少 app.security.hmac-secret，请通过 APP_SECURITY_HMAC_SECRET 配置");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "app.security.hmac-secret 至少需要 32 个 UTF-8 字节");
        }
        this.secretKey = new SecretKeySpec(secretBytes, ALGORITHM);
    }

    public String hash(String input) {
        validateInput(input);
        return HexFormat.of().formatHex(hmac(input));
    }

    public boolean matches(String input, String expectedHash) {
        if (!StringUtils.hasText(input)
                || input.length() > MAX_INPUT_CHARS
                || !StringUtils.hasText(expectedHash)
                || expectedHash.length() != SHA_256_HEX_LENGTH) {
            return false;
        }
        try {
            byte[] expected = HexFormat.of().parseHex(expectedHash);
            return MessageDigest.isEqual(hmac(input), expected);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private byte[] hmac(String input) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(secretKey);
            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC 摘要计算失败", exception);
        }
    }

    private void validateInput(String input) {
        if (!StringUtils.hasText(input)) {
            throw new IllegalArgumentException("HMAC 输入不能为空");
        }
        if (input.length() > MAX_INPUT_CHARS) {
            throw new IllegalArgumentException("HMAC 输入长度超过限制");
        }
    }
}
