package com.campus.jobagent.modules.file.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.audit.OperationLog;
import com.campus.jobagent.modules.file.dto.ChunkCompleteRequest;
import com.campus.jobagent.modules.file.dto.ChunkInitRequest;
import com.campus.jobagent.modules.file.entity.FileRecord;
import com.campus.jobagent.modules.file.service.FileService;
import com.campus.jobagent.modules.file.vo.ChunkInitView;
import com.campus.jobagent.modules.file.vo.ChunkStatusView;
import com.campus.jobagent.modules.file.vo.FileRecordView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 文件上传接口（成员2：文件安全与日志），统一前缀 /api/v1/files。
 *
 * <p>分片上传流程（前端）：
 * <pre>
 * 1. POST /api/v1/files/chunk/init            携带 fileName / fileSize / fileHash
 *    -> instant = true：秒传成功，直接用返回的 url
 *    -> instant = false：拿到 uploadId / totalChunks / uploadedChunks（续传时跳过已有分片）
 * 2. POST /api/v1/files/chunk/{uploadId}/{i}  逐片上传（form-data: chunk；可选 query: chunkHash=分片MD5）
 * 3. GET  /api/v1/files/chunk/{uploadId}      断点续传前查询已上传分片
 * 4. POST /api/v1/files/chunk/{uploadId}/complete  合并 + 整文件 SHA-256 校验，返回 fileId 与 url
 * </pre>
 *
 * <p>权限：仅要求登录（所有角色都可能上传附件），具体业务归属由引用该文件的模块校验。
 */
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping("/chunk/init")
    @OperationLog(module = "file", action = "INIT_CHUNK_UPLOAD", targetType = "file",
            description = "初始化分片上传（含秒传判定）")
    public Result<ChunkInitView> init(@Valid @RequestBody ChunkInitRequest request,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        Long userId = principal == null ? null : principal.userId();
        return Result.ok(fileService.initChunk(request, userId));
    }

    @PostMapping("/chunk/{uploadId}/{chunkIndex}")
    @OperationLog(module = "file", action = "UPLOAD_CHUNK", targetType = "file",
            description = "上传单个分片")
    public Result<ChunkStatusView> uploadChunk(@PathVariable String uploadId,
                                               @PathVariable int chunkIndex,
                                               @RequestParam("chunk") MultipartFile chunk,
                                               @RequestParam(value = "chunkHash", required = false) String chunkHash) {
        return Result.ok(fileService.uploadChunk(uploadId, chunkIndex, chunk, chunkHash));
    }

    @GetMapping("/chunk/{uploadId}")
    public Result<ChunkStatusView> chunkStatus(@PathVariable String uploadId) {
        return Result.ok(fileService.chunkStatus(uploadId));
    }

    @PostMapping("/chunk/{uploadId}/complete")
    @OperationLog(module = "file", action = "MERGE_FILE_CHUNK", targetType = "file",
            description = "合并分片并做整文件校验")
    public Result<FileRecordView> complete(@PathVariable String uploadId,
                                           @RequestBody(required = false) ChunkCompleteRequest request) {
        String expectedHash = request == null ? null : request.fileHash();
        return Result.ok(fileService.completeChunk(uploadId, expectedHash));
    }

    @GetMapping("/{fileId}")
    public Result<FileRecordView> meta(@PathVariable Long fileId) {
        return Result.ok(fileService.getRecord(fileId));
    }

    /**
     * 读取文件内容。预览类格式（PDF/图片）走 inline，其余按下载处理。
     */
    @GetMapping("/{fileId}/content")
    public ResponseEntity<Resource> content(@PathVariable Long fileId) {
        FileRecord record = fileService.requireRecord(fileId);
        Resource resource = fileService.loadContent(fileId);
        String fileName = record.getFileName() == null ? "file" : record.getFileName();
        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        boolean inline = isPreviewable(record.getExtension());
        String disposition = (inline ? "inline" : "attachment")
                + "; filename=\"" + encodedName + "\"; filename*=UTF-8''" + encodedName;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .contentType(mediaTypeOf(record.getExtension()))
                .body(resource);
    }

    private boolean isPreviewable(String extension) {
        if (extension == null) {
            return false;
        }
        return switch (extension.toLowerCase()) {
            case "pdf", "png", "jpg", "jpeg", "gif", "webp", "txt", "md" -> true;
            default -> false;
        };
    }

    private MediaType mediaTypeOf(String extension) {
        if (extension == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        return switch (extension.toLowerCase()) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "txt", "md" -> new MediaType("text", "plain", StandardCharsets.UTF_8);
            case "doc" -> MediaType.parseMediaType("application/msword");
            case "docx" -> MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            case "xls" -> MediaType.parseMediaType("application/vnd.ms-excel");
            case "xlsx" -> MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case "zip" -> MediaType.parseMediaType("application/zip");
            case "mp4" -> MediaType.parseMediaType("video/mp4");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
