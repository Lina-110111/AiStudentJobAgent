package com.campus.jobagent.modules.file.vo;

import java.util.List;

/**
 * 分片上传初始化结果。
 *
 * @param instant        是否秒传（true 表示服务端已有同内容文件，无需再传分片）
 * @param uploadId       分片会话 id，非秒传时后续上传/续传/合并都用它
 * @param fileId         秒传命中时的文件 id
 * @param fileName       原始文件名
 * @param fileSize       文件字节数
 * @param chunkSize      服务端确认的分片大小
 * @param totalChunks    分片总数
 * @param uploadedChunks 已存在分片的下标（断点续传时前端据此跳过）
 * @param url            文件访问地址（秒传时为可直接访问的 content 地址）
 */
public record ChunkInitView(
        boolean instant,
        String uploadId,
        Long fileId,
        String fileName,
        long fileSize,
        int chunkSize,
        int totalChunks,
        List<Integer> uploadedChunks,
        String url) {
}
