package com.campus.jobagent.modules.file.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 文件元信息表（成员2：文件安全与日志）。
 *
 * <p>key = 文件内容 SHA-256。同一份内容只存一份物理文件，ref_count 记录被引用次数，
 * 实现“秒传”（上传前按 hash 命中即可跳过传输）与“去重”（多业务共用同一物理文件）。
 *
 * <p>注意：本表不使用逻辑删除，因为 file_hash 需要唯一约束；删除物理文件属于运维动作，
 * 由定时清理任务按 ref_count = 0 处理，不做软删除。
 */
@TableName("file_record")
public class FileRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文件内容 SHA-256（64 位小写十六进制），唯一。 */
    private String fileHash;

    /** 原始文件名，仅用于展示与下载时的默认文件名。 */
    private String fileName;

    /** 字节数。 */
    private Long fileSize;

    /** MIME 类型。 */
    private String contentType;

    /** 扩展名（小写，不含点）。 */
    private String extension;

    /** 相对存储路径，形如 ab/abcdef...pdf，不对外暴露绝对路径。 */
    private String storagePath;

    /** 引用次数，秒传/去重每次命中 +1。 */
    private Integer refCount;

    /** 首次上传者 user id。 */
    private Long uploaderId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFileHash() {
        return fileHash;
    }

    public void setFileHash(String fileHash) {
        this.fileHash = fileHash;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getExtension() {
        return extension;
    }

    public void setExtension(String extension) {
        this.extension = extension;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public Integer getRefCount() {
        return refCount;
    }

    public void setRefCount(Integer refCount) {
        this.refCount = refCount;
    }

    public Long getUploaderId() {
        return uploaderId;
    }

    public void setUploaderId(Long uploaderId) {
        this.uploaderId = uploaderId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
