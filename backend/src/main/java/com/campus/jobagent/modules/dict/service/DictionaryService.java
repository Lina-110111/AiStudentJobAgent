package com.campus.jobagent.modules.dict.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.dict.dto.DictItemRequest;
import com.campus.jobagent.modules.dict.dto.DictTypeRequest;
import com.campus.jobagent.modules.dict.vo.DictionaryTypeView;
import com.campus.jobagent.modules.dict.vo.DictionaryView;

public interface DictionaryService {

    DictionaryView runtime(String dictCode);

    PageResult<DictionaryTypeView> page(Integer page, Integer size, String keyword, Integer status);

    DictionaryView createType(DictTypeRequest request, Long operatorUserId,
                              String ipAddress, String userAgent);

    DictionaryView updateType(String dictCode, DictTypeRequest request, Long operatorUserId,
                              String ipAddress, String userAgent);

    DictionaryView updateTypeStatus(String dictCode, Integer status, Long operatorUserId,
                                    String ipAddress, String userAgent);

    DictionaryView items(String dictCode, boolean includeDisabled);

    DictionaryView createItem(String dictCode, DictItemRequest request, Long operatorUserId,
                              String ipAddress, String userAgent);

    DictionaryView updateItem(Long id, DictItemRequest request, Long operatorUserId,
                              String ipAddress, String userAgent);

    void deleteItem(Long id, Long operatorUserId, String ipAddress, String userAgent);
}
