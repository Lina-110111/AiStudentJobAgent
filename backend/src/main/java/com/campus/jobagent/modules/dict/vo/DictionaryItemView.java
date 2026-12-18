package com.campus.jobagent.modules.dict.vo;

public record DictionaryItemView(
        Long id,
        String dictCode,
        String itemValue,
        String itemLabel,
        Integer sortNo,
        Integer status,
        String remark
) {
}
