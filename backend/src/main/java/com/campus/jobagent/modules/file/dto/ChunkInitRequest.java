package com.campus.jobagent.modules.file.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 分片上传初始化请求。
 *
 * <p>前端先算好整个文件的 SHA-256 与大小再调本接口：
 * 若 hash 已存在，直接返回秒传结果（instant = true），无需再传任何分片。
 */
public record ChunkInitRequest(

        @NotBlank(message = "文件名不能为空")
        @Size(max = 255, message = "文件名过长")
        String fileName,

        @NotNull(message = "文件大小不能为空")
        @Positive(message = "文件大小必须大于 0")
        Long fileSize,

        /** 整文件 SHA-256，64 位十六进制（大小写不敏感）。 */
        @NotBlank(message = "文件 hash 不能为空")
        @Pattern(regexp = "(?i)^[a-f0-9]{64}$", message = "文件 hash 必须是 SHA-256 十六进制串")
        String fileHash,

        /** 分片大小，可不传，默认 5MB，允许 256KB ~ 10MB。 */
        @Min(value = 262144, message = "分片大小不能小于 256KB")
        @Max(value = 10485760, message = "分片大小不能大于 10MB")
        Integer chunkSize,

        @Size(max = 150, message = "contentType 过长")
        String contentType) {
}
