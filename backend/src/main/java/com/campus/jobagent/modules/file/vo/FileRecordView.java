package com.campus.jobagent.modules.file.vo;

/**
 * 文件元信息视图，对外只暴露 fileId 与访问地址，不暴露服务器真实路径。
 *
 * @param fileId      文件 id
 * @param fileName    原始文件名
 * @param fileSize    字节数
 * @param fileHash    SHA-256
 * @param contentType MIME 类型
 * @param url         文件访问地址
 * @param instant     本次是否由秒传/去重命中（未真正上传字节）
 */
public record FileRecordView(
        Long fileId,
        String fileName,
        long fileSize,
        String fileHash,
        String contentType,
        String url,
        boolean instant) {
}
