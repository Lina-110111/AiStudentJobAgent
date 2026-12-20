package com.campus.jobagent.modules.job.vo;

import java.util.List;

/**
 * 岗位企业列表的 Redis 缓存包装类型。
 *
 * <p>使用具体类型让 JSON 反序列化保留元素类型，避免直接读取 {@code List.class} 丢失泛型。
 */
public record CompanyOptionCache(List<CompanyOption> companies) {

    public CompanyOptionCache {
        companies = companies == null ? List.of() : List.copyOf(companies);
    }
}
