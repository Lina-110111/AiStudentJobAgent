package com.campus.jobagent.modules.search.dto;

public record PolicySearchQuery(
        String keyword,
        Long categoryId,
        String status,
        Integer page,
        Integer size,
        String searchAfter
) {
}
