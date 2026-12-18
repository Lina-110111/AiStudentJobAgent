package com.campus.jobagent.modules.search.vo;

import java.util.List;

/**
 * 全文检索分页结果。lastSort 为最后一条命中的排序值数组，
 * 下一页作为 searchAfter 回传即可实现深分页；为 null 表示已到最后一页。
 */
public record SearchPageResult<T>(
        List<T> records,
        long total,
        long page,
        long size,
        List<Object> lastSort
) {
}
