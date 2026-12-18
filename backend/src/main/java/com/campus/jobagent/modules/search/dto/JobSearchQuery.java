package com.campus.jobagent.modules.search.dto;

/**
 * 岗位全文检索查询参数。searchAfter 为上一页返回的 lastSort 序列化后的 JSON 数组字符串，
 * 用于深分页（search_after）；为空时走普通 from/size 分页。
 */
public record JobSearchQuery(
        String keyword,
        String city,
        String jobType,
        String status,
        Integer page,
        Integer size,
        String searchAfter
) {
}
