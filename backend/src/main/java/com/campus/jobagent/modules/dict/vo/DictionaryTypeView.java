package com.campus.jobagent.modules.dict.vo;

public record DictionaryTypeView(
        Long id,
        String dictCode,
        String dictName,
        String description,
        Integer status,
        long itemCount
) {
}
