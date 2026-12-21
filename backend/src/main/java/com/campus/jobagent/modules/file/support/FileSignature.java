package com.campus.jobagent.modules.file.support;

import java.util.Locale;

/**
 * 文件头（魔数）校验（成员2：文件类型和大小校验）。
 *
 * <p>扩展名白名单只能拦住「明显不对的后缀」，拦不住把 {@code virus.exe} 改名成
 * {@code 简历.pdf} 这种绕过。这里补一层：读文件开头若干字节，按扩展名比对真实文件签名，
 * 内容与后缀不符直接拒绝，属于「文件类型校验」的第二道闸。
 *
 * <p>守卫点：
 * <ul>
 *   <li>{@code FileServiceImpl#uploadChunk} 第 0 片落盘前——坏文件在第一个分片就被拦下，
 *       不用等 100MB 传完再报错；</li>
 *   <li>{@code FileServiceImpl#completeChunk} 合并完成后——对最终落盘内容再验一次，
 *       覆盖上线前创建的老会话。</li>
 * </ul>
 *
 * <p>注意：doc/docx/xls/xlsx/ppt/pptx 只有 OLE2（97-2003）和 ZIP（OOXML）两种容器，
 * 所以这六种格式共用容器判断，能区分「Office 文档 vs 可执行文件」，但不区分具体哪一种
 * Office 格式；txt/md 没有固定魔数，改用「是否为文本」的启发式判断。
 */
public final class FileSignature {

    /** 判断所有支持的格式只需要文件开头这么多字节。 */
    public static final int SNIFF_LENGTH = 512;

    /** 97-2003 版 Office（doc/xls/ppt）与 MSI 等使用的复合文档容器。 */
    private static final byte[] OLE2 = {
            (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1
    };
    private static final byte[] PNG = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] SEVEN_ZIP = {0x37, 0x7A, (byte) 0xBC, (byte) 0xAF, 0x27, 0x1C};
    /** RAR4 与 RAR5 的前 6 字节相同：Rar!\x1A\x07。 */
    private static final byte[] RAR = {'R', 'a', 'r', '!', 0x1A, 0x07};

    private FileSignature() {
    }

    /**
     * 判断文件头是否与扩展名匹配。
     *
     * @param extension 小写扩展名，如 {@code pdf}
     * @param head      文件开头的字节（建议 {@link #SNIFF_LENGTH} 字节）
     */
    public static boolean matches(String extension, byte[] head) {
        if (extension == null || head == null || head.length == 0) {
            return false;
        }
        String ext = extension.trim().toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "pdf" -> startsWith(head, 0, "%PDF");
            // Office 六种格式：OOXML 是 ZIP 容器，97-2003 是 OLE2 容器
            case "doc", "xls", "ppt", "docx", "xlsx", "pptx" -> isZip(head) || startsWith(head, 0, OLE2);
            case "zip" -> isZip(head);
            case "rar" -> startsWith(head, 0, RAR);
            case "7z" -> startsWith(head, 0, SEVEN_ZIP);
            case "png" -> startsWith(head, 0, PNG);
            case "jpg", "jpeg" -> startsWith(head, 0, JPEG);
            case "gif" -> startsWith(head, 0, "GIF87a") || startsWith(head, 0, "GIF89a");
            case "webp" -> startsWith(head, 0, "RIFF") && startsWith(head, 8, "WEBP");
            // MP4 的 box 结构：第 5~8 字节固定是 ftyp
            case "mp4" -> startsWith(head, 4, "ftyp");
            // 纯文本没有魔数，退化为「是否像文本」的判断
            case "txt", "md" -> looksLikeText(head);
            default -> false;
        };
    }

    /** ZIP 及其三种起始签名（含空压缩包 PK\x05\x06、跨卷 PK\x07\x08）。 */
    private static boolean isZip(byte[] head) {
        return startsWith(head, 0, "PK\u0003\u0004")
                || startsWith(head, 0, "PK\u0005\u0006")
                || startsWith(head, 0, "PK\u0007\u0008");
    }

    /**
     * 文本文件启发式：带 UTF-16 BOM 直接认；否则不允许出现 NUL 字节，
     * 且不可见控制字符占比不超过 1%（留出少量异常字符的余量）。
     */
    private static boolean looksLikeText(byte[] head) {
        if (head.length >= 2) {
            boolean utf16Le = (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xFE;
            boolean utf16Be = (head[0] & 0xFF) == 0xFE && (head[1] & 0xFF) == 0xFF;
            if (utf16Le || utf16Be) {
                return true;
            }
        }
        int control = 0;
        for (byte value : head) {
            int unsigned = value & 0xFF;
            if (unsigned == 0x00) {
                return false;
            }
            boolean printable = unsigned >= 0x20 || unsigned == 0x09 || unsigned == 0x0A
                    || unsigned == 0x0B || unsigned == 0x0C || unsigned == 0x0D;
            if (!printable && unsigned != 0x7F) {
                control++;
            }
        }
        return control * 100 <= head.length;
    }

    private static boolean startsWith(byte[] head, int offset, String ascii) {
        if (head.length < offset + ascii.length()) {
            return false;
        }
        for (int index = 0; index < ascii.length(); index++) {
            if ((head[offset + index] & 0xFF) != (ascii.charAt(index) & 0xFF)) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWith(byte[] head, int offset, byte[] magic) {
        if (head.length < offset + magic.length) {
            return false;
        }
        for (int index = 0; index < magic.length; index++) {
            if (head[offset + index] != magic[index]) {
                return false;
            }
        }
        return true;
    }
}
