package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 简历文件存储。文件保存在本地目录（默认 uploads/resume），
 * 数据库只记录相对路径，避免暴露服务器绝对路径。
 */
@Component
public class ResumeFileStorage {

    private static final Logger log = LoggerFactory.getLogger(ResumeFileStorage.class);

    private static final Set<String> ALLOWED_TYPES = Set.of("PDF", "DOC", "DOCX", "TXT");

    private static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;

    private final Path root;

    public ResumeFileStorage(@Value("${app.upload.resume-dir:uploads/resume}") String directory) {
        this.root = Paths.get(directory).toAbsolutePath().normalize();
    }

    /**
     * 保存上传文件并返回可写入数据库的相对路径。
     */
    public String store(MultipartFile file, Long userId) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.PARAM_INVALID, "请选择需要上传的简历文件");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BizException(ResultCode.PARAM_INVALID, "简历文件不能超过 10 MB");
        }
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = detectExtension(originalName);
        if (!ALLOWED_TYPES.contains(extension)) {
            throw new BizException(ResultCode.PARAM_INVALID, "仅支持 PDF、Word（doc/docx）和 TXT 格式的简历");
        }
        verifySignature(file, extension);

        String relativePath = userId + "/" + UUID.randomUUID().toString().replace("-", "") + "."
                + extension.toLowerCase(Locale.ROOT);
        Path target = resolveSafely(relativePath);
        try {
            Files.createDirectories(target.getParent());
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            log.error("保存简历文件失败: {}", exception.getMessage());
            throw new BizException(ResultCode.SYSTEM_ERROR, "简历文件保存失败，请稍后重试");
        }
        return relativePath;
    }

    /**
     * 读取已保存文件，用于预览与下载。
     */
    public Resource load(String relativePath) {
        Path path = resolveSafely(relativePath);
        if (!Files.isReadable(path)) {
            throw new BizException(ResultCode.NOT_FOUND, "简历原文件不存在或已被清理");
        }
        return new PathResource(path);
    }

    public Path loadPath(String relativePath) {
        Path path = resolveSafely(relativePath);
        if (!Files.isReadable(path)) {
            throw new BizException(ResultCode.NOT_FOUND, "简历原文件不存在或已被清理");
        }
        return path;
    }

    public void deleteQuietly(String relativePath) {
        try {
            Files.deleteIfExists(resolveSafely(relativePath));
        } catch (Exception exception) {
            log.warn("清理简历文件失败: {}", exception.getMessage());
        }
    }

    public String detectExtension(String originalName) {
        int index = originalName.lastIndexOf('.');
        if (index < 0 || index == originalName.length() - 1) {
            return "";
        }
        return originalName.substring(index + 1).trim().toUpperCase(Locale.ROOT);
    }

    private Path resolveSafely(String relativePath) {
        Path path = root.resolve(relativePath).normalize();
        if (!path.startsWith(root)) {
            throw new BizException(ResultCode.PARAM_INVALID, "简历文件路径不合法");
        }
        return path;
    }

    private void verifySignature(MultipartFile file, String extension) {
        byte[] head = new byte[8];
        try (InputStream inputStream = file.getInputStream()) {
            int read = inputStream.read(head);
            if (read <= 0) {
                throw new BizException(ResultCode.PARAM_INVALID, "简历文件内容为空");
            }
        } catch (IOException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, "简历文件无法读取，请重新上传");
        }
        switch (extension) {
            case "PDF" -> requirePrefix(head, "%PDF".getBytes(StandardCharsets.US_ASCII), "文件内容不是有效的 PDF");
            case "DOCX" -> requirePrefix(head, new byte[]{0x50, 0x4B, 0x03, 0x04}, "文件内容不是有效的 DOCX");
            case "DOC" -> requirePrefix(head, new byte[]{(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0}, "文件内容不是有效的 DOC");
            default -> {
                // TXT 只做空文件校验；二进制内容会在文本提取阶段被拒绝。
            }
        }
    }

    private void requirePrefix(byte[] content, byte[] expected, String message) {
        if (content.length < expected.length) {
            throw new BizException(ResultCode.PARAM_INVALID, message);
        }
        for (int index = 0; index < expected.length; index++) {
            if (content[index] != expected[index]) {
                throw new BizException(ResultCode.PARAM_INVALID, message);
            }
        }
    }
}