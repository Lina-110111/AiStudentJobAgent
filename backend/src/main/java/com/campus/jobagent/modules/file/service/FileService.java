package com.campus.jobagent.modules.file.service;

import com.campus.jobagent.modules.file.dto.ChunkInitRequest;
import com.campus.jobagent.modules.file.entity.FileRecord;
import com.campus.jobagent.modules.file.vo.ChunkInitView;
import com.campus.jobagent.modules.file.vo.ChunkStatusView;
import com.campus.jobagent.modules.file.vo.FileRecordView;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件服务（成员2：文件安全与日志）。
 *
 * <p>能力：分片上传、断点续传、分片校验、整文件校验、秒传、按内容 hash 去重。
 */
public interface FileService {

    /** 初始化上传：命中同一 hash 时直接秒传，否则创建分片会话。 */
    ChunkInitView initChunk(ChunkInitRequest request, Long uploaderId);

    /** 上传单个分片（可重复上传覆盖，天然幂等）；chunkHash 为分片 MD5，选填但建议传。 */
    ChunkStatusView uploadChunk(String uploadId, int chunkIndex, MultipartFile chunk, String chunkHash);

    /** 查询分片进度，用于断点续传。 */
    ChunkStatusView chunkStatus(String uploadId);

    /** 合并分片并做整文件 SHA-256 校验，返回落库后的文件信息。 */
    FileRecordView completeChunk(String uploadId, String expectedHash);

    /** 按 id 查询文件元信息。 */
    FileRecordView getRecord(Long fileId);

    /** 读取文件内容，用于预览/下载。 */
    Resource loadContent(Long fileId);

    /** 获取实体记录（供其他模块引用文件时使用）。 */
    FileRecord requireRecord(Long fileId);
}
