package com.campus.jobagent.modules.file.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.file.dto.ChunkInitRequest;
import com.campus.jobagent.modules.file.dto.ChunkSession;
import com.campus.jobagent.modules.file.entity.FileRecord;
import com.campus.jobagent.modules.file.mapper.FileRecordMapper;
import com.campus.jobagent.modules.file.support.FileSignature;
import com.campus.jobagent.modules.file.vo.ChunkInitView;
import com.campus.jobagent.modules.file.vo.ChunkStatusView;
import com.campus.jobagent.modules.file.vo.FileRecordView;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * 文件服务实现（成员2：文件安全与日志）。
 *
 * <p>存储布局（默认根目录 uploads/file，可用 app.upload.file-dir 覆盖）：
 * <pre>
 * uploads/file/
 *   .chunks/{uploadId}/session.json   分片会话元信息（重启后仍可续传）
 *   .chunks/{uploadId}/{index}.part   已上传分片
 *   objects/{hash前2位}/{hash}.{ext}   合并后的物理文件，全库唯一
 * </pre>
 *
 * <p>三条安全线：
 * <ol>
 *   <li>单分片大小必须等于服务端计算的期望值，防止缺字节/多字节；</li>
 *   <li>可选的分片 MD5 校验（chunkHash），坏分片立即拒绝并可重传；</li>
 *   <li>合并后重算整文件 SHA-256，与初始化声明的 hash 比对，不一致绝不落库。</li>
 * </ol>
 */
@Service
public class FileServiceImpl implements FileService {

    private static final Logger log = LoggerFactory.getLogger(FileServiceImpl.class);

    /** 默认分片 5MB，与 multipart 单文件 10MB 上限留足余量。 */
    static final int DEFAULT_CHUNK_SIZE = 5 * 1024 * 1024;
    static final int MIN_CHUNK_SIZE = 256 * 1024;
    static final int MAX_CHUNK_SIZE = 10 * 1024 * 1024;
    /** 单文件上限 200MB，避免磁盘被单次上传打满。 */
    static final long MAX_FILE_SIZE = 200L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md",
            "png", "jpg", "jpeg", "gif", "webp", "zip", "rar", "7z", "mp4");

    private static final String SESSION_FILE = "session.json";

    private final FileRecordMapper fileRecordMapper;
    private final ObjectMapper objectMapper;
    private final Path root;
    private final Path chunkRoot;
    private final Path objectRoot;

    public FileServiceImpl(FileRecordMapper fileRecordMapper,
                           ObjectMapper objectMapper,
                           @Value("${app.upload.file-dir:uploads/file}") String directory) {
        this.fileRecordMapper = fileRecordMapper;
        this.objectMapper = objectMapper;
        this.root = Paths.get(directory).toAbsolutePath().normalize();
        this.chunkRoot = root.resolve(".chunks");
        this.objectRoot = root.resolve("objects");
        try {
            Files.createDirectories(chunkRoot);
            Files.createDirectories(objectRoot);
        } catch (IOException exception) {
            throw new IllegalStateException("无法初始化文件存储目录: " + root, exception);
        }
    }

    @Override
    @Transactional
    public ChunkInitView initChunk(ChunkInitRequest request, Long uploaderId) {
        String fileName = sanitizeFileName(request.fileName());
        String hash = normalizeHash(request.fileHash());
        if (request.fileSize() == null || request.fileSize() <= 0 || request.fileSize() > MAX_FILE_SIZE) {
            throw new BizException(ResultCode.PARAM_INVALID, "文件大小必须在 1B ~ 200MB 之间");
        }
        int chunkSize = request.chunkSize() == null ? DEFAULT_CHUNK_SIZE : request.chunkSize();
        int totalChunks = (int) ((request.fileSize() + chunkSize - 1) / chunkSize);

        // 秒传：内容已存在则直接复用，物理文件不再重复存储
        FileRecord existing = findByHash(hash);
        if (existing != null) {
            increaseRefCount(existing.getId());
            log.info("命中秒传/去重: hash={}, fileId={}, fileName={}", hash, existing.getId(), fileName);
            return new ChunkInitView(true, null, existing.getId(), fileName, request.fileSize(),
                    chunkSize, totalChunks, allChunks(totalChunks), contentUrl(existing.getId()));
        }

        String uploadId = UUID.randomUUID().toString().replace("-", "");
        ChunkSession session = new ChunkSession(uploadId, fileName, request.fileSize(), hash, chunkSize,
                totalChunks, request.contentType(), uploaderId, System.currentTimeMillis());
        writeSession(session);
        log.info("创建分片上传会话: uploadId={}, fileName={}, size={}, totalChunks={}",
                uploadId, fileName, request.fileSize(), totalChunks);
        return new ChunkInitView(false, uploadId, null, fileName, request.fileSize(), chunkSize,
                totalChunks, uploadedChunks(uploadId, totalChunks), null);
    }

    @Override
    public ChunkStatusView uploadChunk(String uploadId, int chunkIndex, MultipartFile chunk, String chunkHash) {
        ChunkSession session = readSession(uploadId);
        if (chunkIndex < 0 || chunkIndex >= session.totalChunks()) {
            throw new BizException(ResultCode.PARAM_INVALID,
                    "分片下标越界，应在 0 ~ " + (session.totalChunks() - 1) + " 之间");
        }
        if (chunk == null || chunk.isEmpty()) {
            throw new BizException(ResultCode.PARAM_INVALID, "分片内容为空");
        }
        long expectedSize = expectedChunkSize(session, chunkIndex);
        if (chunk.getSize() != expectedSize) {
            throw new BizException(ResultCode.PARAM_INVALID,
                    "分片大小不正确，期望 " + expectedSize + " 字节，实际 " + chunk.getSize() + " 字节");
        }

        Path dir = sessionDir(uploadId);
        Path part = dir.resolve(chunkIndex + ".part");
        Path temp = dir.resolve(chunkIndex + ".uploading");
        try {
            Files.createDirectories(dir);
            try (InputStream inputStream = chunk.getInputStream()) {
                Files.copy(inputStream, temp, StandardCopyOption.REPLACE_EXISTING);
            }
            // 分片校验：比对客户端上报的 MD5，坏分片直接删除并让前端重传
            if (StringUtils.hasText(chunkHash)) {
                String actual = digestHex(temp, "MD5");
                if (!actual.equalsIgnoreCase(chunkHash.trim())) {
                    Files.deleteIfExists(temp);
                    log.warn("分片校验失败: uploadId={}, index={}, expect={}, actual={}",
                            uploadId, chunkIndex, chunkHash, actual);
                    throw new BizException(ResultCode.PARAM_INVALID, "分片校验失败，请重新上传该分片");
                }
            }
            // 文件类型校验（第二道闸）：第 0 片带文件头，先验真实格式再落盘，
            // 把「exe 改后缀成 pdf」这类绕过在第一个分片就拦下，不用等整包传完。
            if (chunkIndex == 0) {
                try {
                    validateFileSignature(temp, session.fileName());
                } catch (BizException exception) {
                    deleteQuietly(temp);
                    throw exception;
                }
            }
            Files.move(temp, part, StandardCopyOption.REPLACE_EXISTING);
        } catch (BizException exception) {
            throw exception;
        } catch (IOException exception) {
            log.error("保存分片失败: uploadId={}, index={}, error={}", uploadId, chunkIndex, exception.getMessage());
            throw new BizException(ResultCode.SYSTEM_ERROR, "分片保存失败，请稍后重试");
        }
        return statusView(session);
    }

    @Override
    public ChunkStatusView chunkStatus(String uploadId) {
        return statusView(readSession(uploadId));
    }

    @Override
    @Transactional
    public FileRecordView completeChunk(String uploadId, String expectedHash) {
        ChunkSession session = readSession(uploadId);
        List<Integer> missing = missingChunks(uploadId, session.totalChunks());
        if (!missing.isEmpty()) {
            throw new BizException(ResultCode.CONFLICT,
                    "还有 " + missing.size() + " 个分片未上传，例如第 " + missing.get(0) + " 片");
        }

        Path dir = sessionDir(uploadId);
        Path merged = dir.resolve("merged.tmp");
        String actualHash;
        try {
            actualHash = mergeAndHash(session, merged);
        } catch (IOException exception) {
            log.error("合并分片失败: uploadId={}, error={}", uploadId, exception.getMessage());
            deleteQuietly(merged);
            throw new BizException(ResultCode.SYSTEM_ERROR, "分片合并失败，请重试");
        }

        // 整文件校验：服务端重算结果必须与初始化时声明的一致
        boolean hashMatched = actualHash.equalsIgnoreCase(session.fileHash())
                && (!StringUtils.hasText(expectedHash) || actualHash.equalsIgnoreCase(expectedHash.trim()));
        if (!hashMatched) {
            deleteQuietly(merged);
            deleteRecursivelyQuietly(dir);
            log.warn("整文件校验失败: uploadId={}, declare={}, actual={}", uploadId, session.fileHash(), actualHash);
            throw new BizException(ResultCode.CONFLICT, "文件校验失败：内容与声明的 hash 不一致，请重新上传");
        }

        // 文件类型校验（第二道闸）：按合并后的最终内容再验一次文件头，
        // 覆盖上线前创建的老会话，保证落库文件的内容与后缀一致。
        try {
            validateFileSignature(merged, session.fileName());
        } catch (BizException exception) {
            deleteQuietly(merged);
            deleteRecursivelyQuietly(dir);
            throw exception;
        }

        // 上传期间可能已有别的请求先完成了同样内容 -> 直接去重
        FileRecord existing = findByHash(actualHash);
        if (existing != null) {
            deleteQuietly(merged);
            deleteRecursivelyQuietly(dir);
            increaseRefCount(existing.getId());
            log.info("合并阶段命中去重: hash={}, fileId={}", actualHash, existing.getId());
            return toView(existing, true);
        }

        String extension = extensionOf(session.fileName());
        String relativePath = actualHash.substring(0, 2) + "/" + actualHash
                + (extension.isEmpty() ? "" : "." + extension);
        Path target = resolveObjectPath(relativePath);
        try {
            Files.createDirectories(target.getParent());
            Files.move(merged, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            log.error("文件落盘失败: uploadId={}, error={}", uploadId, exception.getMessage());
            throw new BizException(ResultCode.SYSTEM_ERROR, "文件保存失败，请稍后重试");
        }

        FileRecord record = new FileRecord();
        record.setFileHash(actualHash);
        record.setFileName(session.fileName());
        record.setFileSize(session.fileSize());
        record.setContentType(session.contentType());
        record.setExtension(extension);
        record.setStoragePath(relativePath);
        record.setRefCount(1);
        record.setUploaderId(session.uploaderId());
        try {
            fileRecordMapper.insert(record);
        } catch (DuplicateKeyException exception) {
            // 多实例可能同时完成相同 hash 的上传：唯一键冲突后收敛到已落库记录并累加引用。
            FileRecord concurrent = findByHash(actualHash);
            deleteRecursivelyQuietly(dir);
            if (concurrent == null) {
                throw exception;
            }
            increaseRefCount(concurrent.getId());
            log.info("并发合并命中去重: hash={}, fileId={}", actualHash, concurrent.getId());
            return toView(concurrent, true);
        }

        deleteRecursivelyQuietly(dir);
        log.info("分片合并完成: uploadId={}, fileId={}, hash={}", uploadId, record.getId(), actualHash);
        return toView(record, false);
    }

    @Override
    public FileRecordView getRecord(Long fileId) {
        return toView(requireRecord(fileId), false);
    }

    @Override
    public Resource loadContent(Long fileId) {
        FileRecord record = requireRecord(fileId);
        Path path = resolveObjectPath(record.getStoragePath());
        if (!Files.isReadable(path)) {
            throw new BizException(ResultCode.NOT_FOUND, "文件不存在或已被清理");
        }
        return new PathResource(path);
    }

    @Override
    public FileRecord requireRecord(Long fileId) {
        if (fileId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "文件 id 不能为空");
        }
        FileRecord record = fileRecordMapper.selectById(fileId);
        if (record == null) {
            throw new BizException(ResultCode.NOT_FOUND, "文件不存在");
        }
        return record;
    }

    // ---------------------------------------------------------------- 内部方法

    private FileRecord findByHash(String hash) {
        return fileRecordMapper.selectOne(new QueryWrapper<FileRecord>()
                .eq("file_hash", hash)
                .last("limit 1"));
    }

    private void increaseRefCount(Long fileId) {
        fileRecordMapper.update(null, new UpdateWrapper<FileRecord>()
                .eq("id", fileId)
                .setSql("ref_count = ref_count + 1"));
    }

    private FileRecordView toView(FileRecord record, boolean instant) {
        return new FileRecordView(record.getId(), record.getFileName(), record.getFileSize(),
                record.getFileHash(), record.getContentType(), contentUrl(record.getId()), instant);
    }

    private String contentUrl(Long fileId) {
        return "/api/v1/files/" + fileId + "/content";
    }

    private ChunkStatusView statusView(ChunkSession session) {
        List<Integer> uploaded = uploadedChunks(session.uploadId(), session.totalChunks());
        return new ChunkStatusView(session.uploadId(), session.fileName(), session.fileSize(),
                session.chunkSize(), session.totalChunks(), uploaded, uploaded.size(),
                uploaded.size() == session.totalChunks());
    }

    private long expectedChunkSize(ChunkSession session, int chunkIndex) {
        if (chunkIndex < session.totalChunks() - 1) {
            return session.chunkSize();
        }
        return session.fileSize() - (long) session.chunkSize() * (session.totalChunks() - 1);
    }

    private List<Integer> allChunks(int totalChunks) {
        return IntStream.range(0, totalChunks).boxed().toList();
    }

    private List<Integer> uploadedChunks(String uploadId, int totalChunks) {
        Path dir = sessionDir(uploadId);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Integer> indexes = new ArrayList<>();
        for (int index = 0; index < totalChunks; index++) {
            if (Files.isRegularFile(dir.resolve(index + ".part"))) {
                indexes.add(index);
            }
        }
        return indexes;
    }

    private List<Integer> missingChunks(String uploadId, int totalChunks) {
        Path dir = sessionDir(uploadId);
        List<Integer> missing = new ArrayList<>();
        for (int index = 0; index < totalChunks; index++) {
            if (!Files.isRegularFile(dir.resolve(index + ".part"))) {
                missing.add(index);
            }
        }
        return missing;
    }

    /** 按序拼接分片并流式计算 SHA-256，避免整文件读进内存。 */
    private String mergeAndHash(ChunkSession session, Path merged) throws IOException {
        MessageDigest digest = sha256();
        try (OutputStream raw = Files.newOutputStream(merged);
             DigestOutputStream out = new DigestOutputStream(raw, digest)) {
            for (int index = 0; index < session.totalChunks(); index++) {
                Files.copy(sessionDir(session.uploadId()).resolve(index + ".part"), out);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private String digestHex(Path path, String algorithm) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("不支持的摘要算法: " + algorithm, exception);
        }
        try (InputStream inputStream = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("当前 JVM 不支持 SHA-256", exception);
        }
    }

    private Path sessionDir(String uploadId) {
        if (!StringUtils.hasText(uploadId) || !uploadId.matches("^[a-f0-9]{32}$")) {
            throw new BizException(ResultCode.PARAM_INVALID, "上传会话 id 不合法");
        }
        Path dir = chunkRoot.resolve(uploadId).normalize();
        if (!dir.startsWith(chunkRoot)) {
            throw new BizException(ResultCode.PARAM_INVALID, "上传会话路径不合法");
        }
        return dir;
    }

    private void writeSession(ChunkSession session) {
        Path dir = sessionDir(session.uploadId());
        try {
            Files.createDirectories(dir);
            objectMapper.writeValue(dir.resolve(SESSION_FILE).toFile(), session);
        } catch (IOException exception) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "创建上传会话失败，请稍后重试");
        }
    }

    private ChunkSession readSession(String uploadId) {
        Path file = sessionDir(uploadId).resolve(SESSION_FILE);
        if (!Files.isRegularFile(file)) {
            throw new BizException(ResultCode.NOT_FOUND, "上传会话不存在或已过期，请重新初始化上传");
        }
        try {
            return objectMapper.readValue(file.toFile(), ChunkSession.class);
        } catch (IOException exception) {
            throw new BizException(ResultCode.NOT_FOUND, "上传会话已损坏，请重新初始化上传");
        }
    }

    /** 物理文件只能落在 objects 目录下，storage_path 是相对 objects 的路径。 */
    private Path resolveObjectPath(String relativePath) {
        Path path = objectRoot.resolve(relativePath).normalize();
        if (!path.startsWith(objectRoot)) {
            throw new BizException(ResultCode.PARAM_INVALID, "文件路径不合法");
        }
        return path;
    }

    /**
     * 文件头（魔数）校验：扩展名声明的是什么，内容就必须是什么。
     *
     * <p>与扩展名白名单互补——白名单拦「明显不被支持的后缀」，这里拦「改后缀伪装」。
     */
    private void validateFileSignature(Path file, String fileName) {
        String extension = extensionOf(fileName);
        byte[] head = readHead(file, FileSignature.SNIFF_LENGTH);
        if (head.length == 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "文件内容为空，无法校验文件类型");
        }
        if (FileSignature.matches(extension, head)) {
            return;
        }
        log.warn("文件类型校验失败: fileName={}, extension={}, head={}", fileName, extension,
                HexFormat.of().formatHex(Arrays.copyOf(head, Math.min(head.length, 16))));
        throw new BizException(ResultCode.PARAM_INVALID,
                "文件内容与后缀不一致：." + extension + " 文件的真实格式校验未通过，请确认文件本身格式后再上传");
    }

    private byte[] readHead(Path file, int length) {
        try (InputStream inputStream = Files.newInputStream(file)) {
            return inputStream.readNBytes(length);
        } catch (IOException exception) {
            log.error("读取文件头失败: file={}, error={}", file, exception.getMessage());
            throw new BizException(ResultCode.SYSTEM_ERROR, "读取文件内容失败，请稍后重试");
        }
    }

    /** 文件名只保留基名，杜绝 ../ 穿越。 */
    static String sanitizeFileName(String fileName) {
        String name = fileName == null ? "" : fileName.trim().replace("\\", "/");
        int index = name.lastIndexOf('/');
        if (index >= 0) {
            name = name.substring(index + 1);
        }
        if (name.isEmpty() || name.contains("..") || name.length() > 255) {
            throw new BizException(ResultCode.PARAM_INVALID, "文件名不合法");
        }
        String extension = extensionOf(name);
        if (extension.isEmpty() || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ResultCode.PARAM_INVALID,
                    "不支持的文件类型，仅允许：" + String.join("/", ALLOWED_EXTENSIONS.stream().sorted().toList()));
        }
        return name;
    }

    static String extensionOf(String fileName) {
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index + 1).trim().toLowerCase(Locale.ROOT);
    }

    static String normalizeHash(String hash) {
        return hash == null ? "" : hash.trim().toLowerCase(Locale.ROOT);
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            log.warn("清理临时文件失败: {}, {}", path, exception.getMessage());
        }
    }

    private void deleteRecursivelyQuietly(Path dir) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(this::deleteQuietly);
        } catch (IOException exception) {
            log.warn("清理分片目录失败: {}, {}", dir, exception.getMessage());
        }
    }
}
