package com.campus.jobagent.modules.file.dto;

import jakarta.validation.constraints.Pattern;

/**
 * 合并分片请求。fileHash 选填，传了会与服务端重算结果再比对一次，双保险。
 */
public record ChunkCompleteRequest(
        @Pattern(regexp = "(?i)^[a-f0-9]{64}$", message = "文件 hash 必须是 SHA-256 十六进制串")
        String fileHash) {
}
