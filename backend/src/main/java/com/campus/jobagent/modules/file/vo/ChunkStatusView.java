package com.campus.jobagent.modules.file.vo;

import java.util.List;

/**
 * 分片上传进度（断点续传查询 / 单片上传后的返回）。
 *
 * @param uploadId       分片会话 id
 * @param fileName       原始文件名
 * @param fileSize       文件字节数
 * @param chunkSize      分片大小
 * @param totalChunks    分片总数
 * @param uploadedChunks 已上传分片下标（升序）
 * @param uploadedCount  已上传分片数
 * @param completed      是否已全部分片到齐，可直接合并
 */
public record ChunkStatusView(
        String uploadId,
        String fileName,
        long fileSize,
        int chunkSize,
        int totalChunks,
        List<Integer> uploadedChunks,
        int uploadedCount,
        boolean completed) {
}
