package com.campus.jobagent.modules.file.dto;

/**
 * 分片上传会话元信息，持久化为上传目录下的 session.json，服务重启后断点续传依然可用。
 */
public record ChunkSession(
        String uploadId,
        String fileName,
        long fileSize,
        String fileHash,
        int chunkSize,
        int totalChunks,
        String contentType,
        Long uploaderId,
        long createdAtEpochMs) {
}
