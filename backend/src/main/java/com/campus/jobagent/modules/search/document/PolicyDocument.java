package com.campus.jobagent.modules.search.document;

/**
 * 政策全文检索文档。时间字段统一用 epoch 毫秒（Long）写入。
 */
public record PolicyDocument(
        Long id,
        String title,
        String issuingDepartment,
        Long publishDate,
        String content,
        String sourceUrl,
        String status,
        String dataSource,
        Long categoryId,
        Long createdAt,
        Long updatedAt
) {
}
