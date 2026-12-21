package com.campus.jobagent.modules.file.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 文件头（魔数）校验单元测试（成员2）：覆盖白名单内每种扩展名的「对得上」与「改后缀伪装」两侧。
 */
class FileSignatureTest {

    private static final byte[] OLE2 = {
            (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1, 0x00
    };
    private static final byte[] ZIP = {'P', 'K', 0x03, 0x04, 0x14, 0x00, 0x00, 0x00};
    private static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};

    @Test
    @DisplayName("PDF：%PDF 开头放行，exe 内容改名 .pdf 拒绝")
    void shouldCheckPdf() {
        assertThat(FileSignature.matches("pdf", bytes("%PDF-1.7\n内容"))).isTrue();
        assertThat(FileSignature.matches("pdf", EXE)).isFalse();
        assertThat(FileSignature.matches("pdf", new byte[0])).isFalse();
    }

    @Test
    @DisplayName("Office 六种格式：ZIP（OOXML）与 OLE2（97-2003）容器都放行，可执行文件拒绝")
    void shouldCheckOfficeDocuments() {
        for (String extension : new String[]{"doc", "docx", "xls", "xlsx", "ppt", "pptx"}) {
            assertThat(FileSignature.matches(extension, ZIP)).as(extension + " + ZIP").isTrue();
            assertThat(FileSignature.matches(extension, OLE2)).as(extension + " + OLE2").isTrue();
            assertThat(FileSignature.matches(extension, EXE)).as(extension + " + EXE").isFalse();
        }
    }

    @Test
    @DisplayName("图片：png/jpg/gif/webp 各自签名通过，互换后缀被拒绝")
    void shouldCheckImages() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        byte[] gif = bytes("GIF89a....");
        byte[] webp = bytes("RIFF1234WEBPVP8 ");

        assertThat(FileSignature.matches("png", png)).isTrue();
        assertThat(FileSignature.matches("jpg", jpeg)).isTrue();
        assertThat(FileSignature.matches("jpeg", jpeg)).isTrue();
        assertThat(FileSignature.matches("gif", gif)).isTrue();
        assertThat(FileSignature.matches("webp", webp)).isTrue();

        // 互换后缀就是伪装，全部拦下
        assertThat(FileSignature.matches("png", jpeg)).isFalse();
        assertThat(FileSignature.matches("jpg", png)).isFalse();
        assertThat(FileSignature.matches("webp", png)).isFalse();
    }

    @Test
    @DisplayName("压缩包与视频：zip/rar/7z/mp4 签名正确识别")
    void shouldCheckArchiveAndVideo() {
        byte[] rar = {'R', 'a', 'r', '!', 0x1A, 0x07, 0x01, 0x00};
        byte[] sevenZip = {0x37, 0x7A, (byte) 0xBC, (byte) 0xAF, 0x27, 0x1C, 0x00, 0x04};
        byte[] mp4 = {0x00, 0x00, 0x00, 0x20, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'};

        assertThat(FileSignature.matches("zip", ZIP)).isTrue();
        assertThat(FileSignature.matches("rar", rar)).isTrue();
        assertThat(FileSignature.matches("7z", sevenZip)).isTrue();
        assertThat(FileSignature.matches("mp4", mp4)).isTrue();

        assertThat(FileSignature.matches("zip", EXE)).isFalse();
        assertThat(FileSignature.matches("mp4", EXE)).isFalse();
    }

    @Test
    @DisplayName("文本：UTF-8 中文放行，含 NUL 的二进制改名 .txt 拒绝")
    void shouldCheckPlainText() {
        assertThat(FileSignature.matches("txt", bytes("姓名：张三\n求职意向：Java 后端开发\n"))).isTrue();
        assertThat(FileSignature.matches("md", bytes("# 简历\n- 熟悉 Spring Boot\n"))).isTrue();
        // UTF-16 BOM
        assertThat(FileSignature.matches("txt", new byte[]{(byte) 0xFF, (byte) 0xFE, 0x41, 0x00})).isTrue();
        // 可执行文件里几乎必有 NUL 字节
        assertThat(FileSignature.matches("txt", new byte[]{0x00, 0x01, 0x02, 0x03})).isFalse();
        assertThat(FileSignature.matches("txt", EXE)).isFalse();
    }

    @Test
    @DisplayName("未知扩展名与空内容一律拒绝")
    void shouldRejectUnknownExtension() {
        assertThat(FileSignature.matches("exe", EXE)).isFalse();
        assertThat(FileSignature.matches("", bytes("%PDF"))).isFalse();
        assertThat(FileSignature.matches(null, bytes("%PDF"))).isFalse();
        assertThat(FileSignature.matches("pdf", null)).isFalse();
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
