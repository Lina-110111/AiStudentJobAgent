package com.campus.jobagent.modules.dict.vo;

import java.util.List;

public record DictionaryView(
        String dictCode,
        String dictName,
        String description,
        Integer status,
        List<DictionaryItemView> items
) {
    public DictionaryView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
