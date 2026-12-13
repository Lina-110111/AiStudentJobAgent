package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 简历原文提取。PDF 使用 PDFBox，DOCX/DOC 使用 Apache POI，TXT 直接读取。
 * 只做文本抽取，不做语义理解。
 */
@Component
public class ResumeTextExtractor {

    private static final Logger log = LoggerFactory.getLogger(ResumeTextExtractor.class);

    private static final int MAX_TEXT_LENGTH = 20000;

    public String extract(Path path, String fileType) {
        String text = switch (fileType == null ? "" : fileType.toUpperCase()) {
            case "PDF" -> fromPdf(path);
            case "DOCX" -> fromDocx(path);
            case "DOC" -> fromDoc(path);
            case "TXT" -> fromTxt(path);
            default -> throw new BizException(ResultCode.PARAM_INVALID, "暂不支持的简历文件类型");
        };
        String normalized = normalize(text);
        if (normalized.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID,
                    "未能从简历中提取到文字，可能是扫描件或纯图片简历，请上传可复制文字的版本");
        }
        return normalized.length() > MAX_TEXT_LENGTH
                ? normalized.substring(0, MAX_TEXT_LENGTH)
                : normalized;
    }

    private String fromPdf(Path path) {
        try (PDDocument document = PDDocument.load(path.toFile())) {
            if (document.isEncrypted()) {
                throw new BizException(ResultCode.PARAM_INVALID, "简历 PDF 已加密，请取消密码后重新上传");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("PDF 解析失败: {}", exception.getMessage());
            throw new BizException(ResultCode.PARAM_INVALID, "PDF 简历解析失败，请确认文件可正常打开");
        }
    }

    private String fromDocx(Path path) {
        try (InputStream inputStream = Files.newInputStream(path);
             XWPFDocument document = new XWPFDocument(inputStream)) {
            StringBuilder builder = new StringBuilder();
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                builder.append(paragraph.getText()).append('\n');
            }
            for (XWPFTable table : document.getTables()) {
                for (XWPFTableRow row : table.getRows()) {
                    for (XWPFTableCell cell : row.getTableCells()) {
                        builder.append(cell.getText()).append('\t');
                    }
                    builder.append('\n');
                }
            }
            return builder.toString();
        } catch (Exception exception) {
            log.warn("DOCX 解析失败: {}", exception.getMessage());
            throw new BizException(ResultCode.PARAM_INVALID, "Word 简历解析失败，请另存为 DOCX 后重新上传");
        }
    }

    private String fromDoc(Path path) {
        try (InputStream inputStream = Files.newInputStream(path);
             HWPFDocument document = new HWPFDocument(inputStream);
             WordExtractor extractor = new WordExtractor(document)) {
            return extractor.getText();
        } catch (Exception exception) {
            log.warn("DOC 解析失败: {}", exception.getMessage());
            throw new BizException(ResultCode.PARAM_INVALID, "旧版 .doc 简历解析失败，请另存为 .docx 或 PDF 后重新上传");
        }
    }

    private String fromTxt(Path path) {
        try {
            byte[] bytes = Files.readAllBytes(path);
            String text = new String(bytes, StandardCharsets.UTF_8);
            long replacementCount = text.chars().filter(value -> value == 0xFFFD).count();
            if (replacementCount > text.length() / 20) {
                text = new String(bytes, "GBK");
            }
            return text;
        } catch (Exception exception) {
            log.warn("TXT 读取失败: {}", exception.getMessage());
            throw new BizException(ResultCode.PARAM_INVALID, "TXT 简历读取失败，请使用 UTF-8 编码重新上传");
        }
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        String withoutControl = text.replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\u00A0', ' ');
        List<String> lines = withoutControl.lines()
                .map(line -> line.replaceAll("[\\t ]{2,}", " ").trim())
                .filter(line -> !line.isEmpty())
                .toList();
        return String.join("\n", lines);
    }
}