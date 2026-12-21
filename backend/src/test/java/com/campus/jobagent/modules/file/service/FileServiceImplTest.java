package com.campus.jobagent.modules.file.service;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.file.dto.ChunkInitRequest;
import com.campus.jobagent.modules.file.entity.FileRecord;
import com.campus.jobagent.modules.file.mapper.FileRecordMapper;
import com.campus.jobagent.modules.file.vo.ChunkInitView;
import com.campus.jobagent.modules.file.vo.ChunkStatusView;
import com.campus.jobagent.modules.file.vo.FileRecordView;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文件服务单元测试（成员2）：覆盖分片上传、断点续传、分片校验、整文件校验、秒传去重。
 *
 * <p>数据库用内存 Map 模拟（只实现本服务用到的 selectOne / insert / update），
 * 存储走 JUnit 临时目录，不依赖 MySQL 与真实磁盘。
 */
class FileServiceImplTest {

    private static final int CHUNK_SIZE = 256 * 1024;
    private static final byte[] PDF_HEADER = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path tempDir;

    private Map<String, FileRecord> table;
    private FileRecordMapper mapper;
    private FileServiceImpl fileService;

    @BeforeEach
    void setUp() {
        table = new LinkedHashMap<>();
        mapper = mock(FileRecordMapper.class);

        // selectOne(Wrapper)：从 wrapper 的绑定参数里取出 file_hash 值做精确匹配
        when(mapper.selectOne(any())).thenAnswer(inv -> {
            AbstractWrapper<?, ?, ?> wrapper = inv.getArgument(0);
            // 先触发生成 SQL 片段，绑定参数才会写进 paramNameValuePairs
            wrapper.getSqlSegment();
            String hash = wrapper.getParamNameValuePairs().values().stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .findFirst()
                    .orElse("");
            return table.get(hash);
        });
        // insert：模拟自增主键
        doAnswer(inv -> {
            FileRecord record = inv.getArgument(0);
            record.setId((long) (table.size() + 1));
            table.put(record.getFileHash(), record);
            return 1;
        }).when(mapper).insert(any(FileRecord.class));
        when(mapper.update(any(), any())).thenReturn(1);

        fileService = new FileServiceImpl(mapper, new ObjectMapper(), tempDir.toString());
    }

    @Test
    @DisplayName("三片上传后合并成功：返回 fileId、按 hash 落盘、分片目录被清理")
    void shouldMergeChunksAndPersistFile() throws IOException {
        byte[] content = randomBytes(3 * CHUNK_SIZE - 1024);
        String hash = sha256(content);

        ChunkInitView init = init(content.length, hash, CHUNK_SIZE);
        assertThat(init.instant()).isFalse();
        assertThat(init.totalChunks()).isEqualTo(3);
        assertThat(init.uploadedChunks()).isEmpty();

        for (int index = 0; index < init.totalChunks(); index++) {
            byte[] slice = slice(content, index);
            ChunkStatusView status = fileService.uploadChunk(init.uploadId(), index,
                    multipart(slice), md5(slice));
            assertThat(status.uploadedCount()).isEqualTo(index + 1);
        }

        ChunkStatusView status = fileService.chunkStatus(init.uploadId());
        assertThat(status.completed()).isTrue();
        assertThat(status.uploadedChunks()).containsExactly(0, 1, 2);

        FileRecordView view = fileService.completeChunk(init.uploadId(), hash);
        assertThat(view.instant()).isFalse();
        assertThat(view.fileSize()).isEqualTo(content.length);
        assertThat(view.url()).isEqualTo("/api/v1/files/" + view.fileId() + "/content");

        Path stored = tempDir.resolve("objects").resolve(hash.substring(0, 2)).resolve(hash + ".pdf");
        assertThat(Files.exists(stored)).isTrue();
        assertThat(sha256(Files.readAllBytes(stored))).isEqualTo(hash);

        assertThat(Files.exists(tempDir.resolve(".chunks").resolve(init.uploadId()))).isFalse();
        assertThat(table).hasSize(1);
    }

    @Test
    @DisplayName("相同内容第二次初始化直接秒传：不产生分片会话")
    void shouldReturnInstantUploadWhenHashExists() throws IOException {
        byte[] content = randomBytes(1024);
        String hash = sha256(content);

        ChunkInitView init = init(content.length, hash, CHUNK_SIZE);
        fileService.uploadChunk(init.uploadId(), 0, multipart(content), md5(content));
        fileService.completeChunk(init.uploadId(), hash);

        ChunkInitView second = init(content.length, hash, CHUNK_SIZE);
        assertThat(second.instant()).isTrue();
        assertThat(second.uploadId()).isNull();
        assertThat(second.fileId()).isNotNull();
        assertThat(second.url()).isEqualTo("/api/v1/files/" + second.fileId() + "/content");
        assertThat(second.uploadedChunks()).containsExactly(0);
        assertThat(table).hasSize(1);
    }

    @Test
    @DisplayName("多实例并发完成相同内容：唯一键冲突后复用已落库记录")
    void shouldConvergeWhenConcurrentInsertHitsUniqueKey() {
        byte[] content = randomBytes(1024);
        String hash = sha256(content);
        ChunkInitView init = init(content.length, hash, CHUNK_SIZE);
        fileService.uploadChunk(init.uploadId(), 0, multipart(content), md5(content));

        FileRecord concurrent = new FileRecord();
        concurrent.setId(7L);
        concurrent.setFileHash(hash);
        concurrent.setFileName("并发上传.pdf");
        concurrent.setFileSize((long) content.length);
        concurrent.setContentType("application/pdf");
        concurrent.setExtension("pdf");
        concurrent.setStoragePath(hash.substring(0, 2) + "/" + hash + ".pdf");
        concurrent.setRefCount(1);

        // 初始化与合并前查询都未命中；另一个实例在插入前抢先提交，本实例插入触发唯一键冲突。
        boolean[] insertAttempted = {false};
        doAnswer(inv -> insertAttempted[0] ? concurrent : null)
                .when(mapper).selectOne(any());
        doAnswer(inv -> {
            insertAttempted[0] = true;
            throw new DuplicateKeyException("uk_file_hash");
        }).when(mapper).insert(any(FileRecord.class));

        FileRecordView view = fileService.completeChunk(init.uploadId(), hash);

        assertThat(view.instant()).isTrue();
        assertThat(view.fileId()).isEqualTo(7L);
        verify(mapper).update(any(), any());
        assertThat(Files.exists(tempDir.resolve(".chunks").resolve(init.uploadId()))).isFalse();
    }

    @Test
    @DisplayName("断点续传：只传剩余分片即可合并，重复分片幂等")
    void shouldSupportResumeAfterPartialUpload() throws IOException {
        byte[] content = randomBytes(2 * CHUNK_SIZE + 10);
        String hash = sha256(content);
        ChunkInitView init = init(content.length, hash, CHUNK_SIZE);

        byte[] first = slice(content, 0);
        fileService.uploadChunk(init.uploadId(), 0, multipart(first), md5(first));

        ChunkStatusView status = fileService.chunkStatus(init.uploadId());
        assertThat(status.uploadedChunks()).containsExactly(0);
        assertThat(status.completed()).isFalse();

        // 重复上传同一分片不应报错，进度保持不变
        fileService.uploadChunk(init.uploadId(), 0, multipart(first), md5(first));
        assertThat(fileService.chunkStatus(init.uploadId()).uploadedChunks()).containsExactly(0);

        for (int index = 1; index < init.totalChunks(); index++) {
            byte[] slice = slice(content, index);
            fileService.uploadChunk(init.uploadId(), index, multipart(slice), md5(slice));
        }
        FileRecordView view = fileService.completeChunk(init.uploadId(), hash);
        assertThat(view.instant()).isFalse();
        assertThat(table).hasSize(1);
    }

    @Test
    @DisplayName("分片大小不对：拒绝并提示期望字节数")
    void shouldRejectChunkWithWrongSize() {
        byte[] content = randomBytes(CHUNK_SIZE * 2);
        ChunkInitView init = init(content.length, sha256(content), CHUNK_SIZE);

        BizException exception = assertThrows(BizException.class,
                () -> fileService.uploadChunk(init.uploadId(), 0, multipart(new byte[1024]), null));
        assertThat(exception.getResultCode()).isEqualTo(ResultCode.PARAM_INVALID);
        assertThat(exception.getMessage()).contains("分片大小不正确");
    }

    @Test
    @DisplayName("分片 MD5 校验失败：拒绝该分片且不写入磁盘")
    void shouldRejectChunkWithWrongHash() {
        byte[] content = randomBytes(CHUNK_SIZE);
        ChunkInitView init = init(content.length, sha256(content), CHUNK_SIZE);

        BizException exception = assertThrows(BizException.class, () -> fileService.uploadChunk(
                init.uploadId(), 0, multipart(content), "00000000000000000000000000000000"));
        assertThat(exception.getResultCode()).isEqualTo(ResultCode.PARAM_INVALID);
        assertThat(exception.getMessage()).contains("分片校验失败");

        Path part = tempDir.resolve(".chunks").resolve(init.uploadId()).resolve("0.part");
        assertThat(Files.exists(part)).isFalse();
        assertThat(fileService.chunkStatus(init.uploadId()).uploadedChunks()).isEmpty();
    }

    @Test
    @DisplayName("整文件 hash 不一致：抛 409 冲突并清空分片会话")
    void shouldRejectWhenWholeFileHashMismatch() {
        byte[] content = randomBytes(1024);
        ChunkInitView init = init(content.length, sha256(randomBytes(64)), CHUNK_SIZE);
        fileService.uploadChunk(init.uploadId(), 0, multipart(content), md5(content));

        BizException exception = assertThrows(BizException.class,
                () -> fileService.completeChunk(init.uploadId(), null));
        assertThat(exception.getResultCode()).isEqualTo(ResultCode.CONFLICT);
        assertThat(exception.getMessage()).contains("文件校验失败");
        assertThat(Files.exists(tempDir.resolve(".chunks").resolve(init.uploadId()))).isFalse();
        assertThat(table).isEmpty();
    }

    @Test
    @DisplayName("分片缺失时不允许合并，提示还缺第几片")
    void shouldRejectMergeWhenChunksMissing() {
        byte[] content = randomBytes(2 * CHUNK_SIZE);
        ChunkInitView init = init(content.length, sha256(content), CHUNK_SIZE);
        fileService.uploadChunk(init.uploadId(), 0, multipart(slice(content, 0)), null);

        BizException exception = assertThrows(BizException.class,
                () -> fileService.completeChunk(init.uploadId(), null));
        assertThat(exception.getResultCode()).isEqualTo(ResultCode.CONFLICT);
        assertThat(exception.getMessage()).contains("未上传");
    }

    @Test
    @DisplayName("会话不存在：断点续传查询返回 404")
    void shouldRejectUnknownSession() {
        BizException exception = assertThrows(BizException.class,
                () -> fileService.chunkStatus("ffffffffffffffffffffffffffffffff"));
        assertThat(exception.getResultCode()).isEqualTo(ResultCode.NOT_FOUND);
    }

    @Test
    @DisplayName("非法文件名（路径穿越/不支持的扩展名）直接拒绝")
    void shouldRejectIllegalFileName() {
        byte[] content = randomBytes(16);
        String hash = sha256(content);

        // 路径穿越只保留基名，不会写到 objects 目录外面
        assertThat(FileServiceImpl.sanitizeFileName("../../etc/passwd.pdf")).isEqualTo("passwd.pdf");
        assertThat(FileServiceImpl.sanitizeFileName("C:\\tmp\\简历.pdf")).isEqualTo("简历.pdf");

        // 白名单外的扩展名、空文件名直接拒绝
        assertThrows(BizException.class, () -> fileService.initChunk(
                new ChunkInitRequest("payload.exe", (long) content.length, hash, CHUNK_SIZE, null), 1L));
        assertThrows(BizException.class, () -> fileService.initChunk(
                new ChunkInitRequest("noextension", (long) content.length, hash, CHUNK_SIZE, null), 1L));
        assertThrows(BizException.class, () -> fileService.initChunk(
                new ChunkInitRequest("   ", (long) content.length, hash, CHUNK_SIZE, null), 1L));
    }

    @Test
    @DisplayName("改后缀伪装：exe 内容改名成 .pdf，第 0 片就被拒绝且不落盘")
    void shouldRejectRenamedExecutable() {
        byte[] payload = new byte[CHUNK_SIZE];
        new Random(7).nextBytes(payload);
        payload[0] = 'M';
        payload[1] = 'Z';   // PE 可执行文件头
        String hash = sha256(payload);
        ChunkInitView init = init(payload.length, hash, CHUNK_SIZE);

        BizException exception = assertThrows(BizException.class,
                () -> fileService.uploadChunk(init.uploadId(), 0, multipart(payload), md5(payload)));
        assertThat(exception.getResultCode()).isEqualTo(ResultCode.PARAM_INVALID);
        assertThat(exception.getMessage()).contains("文件内容与后缀不一致");

        Path part = tempDir.resolve(".chunks").resolve(init.uploadId()).resolve("0.part");
        assertThat(Files.exists(part)).isFalse();
        assertThat(fileService.chunkStatus(init.uploadId()).uploadedChunks()).isEmpty();
    }

    // ------------------------------------------------------------ 辅助

    private ChunkInitView init(long size, String hash, int chunkSize) {
        return fileService.initChunk(
                new ChunkInitRequest("简历.pdf", size, hash, chunkSize, "application/pdf"), 1L);
    }

    private static byte[] slice(byte[] content, int index) {
        return Arrays.copyOfRange(content, index * CHUNK_SIZE,
                Math.min(content.length, (index + 1) * CHUNK_SIZE));
    }

    private MockMultipartFile multipart(byte[] content) {
        return new MockMultipartFile("chunk", "blob", "application/octet-stream", content);
    }

    /** 生成「带真实 PDF 文件头」的随机内容：后缀与内容一致，才能通过文件头（魔数）校验。 */
    private static byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        new Random(size).nextBytes(bytes);
        System.arraycopy(PDF_HEADER, 0, bytes, 0, Math.min(size, PDF_HEADER.length));
        return bytes;
    }

    static String sha256(byte[] content) {
        return digest(content, "SHA-256");
    }

    static String md5(byte[] content) {
        return digest(content, "MD5");
    }

    private static String digest(byte[] content, String algorithm) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(content));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
