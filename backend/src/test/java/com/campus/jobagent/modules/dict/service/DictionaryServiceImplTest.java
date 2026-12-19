package com.campus.jobagent.modules.dict.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.dict.dto.DictItemRequest;
import com.campus.jobagent.modules.dict.dto.DictTypeRequest;
import com.campus.jobagent.modules.dict.entity.DictItem;
import com.campus.jobagent.modules.dict.entity.DictType;
import com.campus.jobagent.modules.dict.mapper.DictItemMapper;
import com.campus.jobagent.modules.dict.mapper.DictTypeMapper;
import com.campus.jobagent.modules.dict.vo.DictionaryView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DictionaryServiceImplTest {

    @Mock private DictTypeMapper typeMapper;
    @Mock private DictItemMapper itemMapper;
    @Mock private AuthAuditService auditService;
    @Mock private RedisCacheService cacheService;

    private DictionaryServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new DictionaryServiceImpl(typeMapper, itemMapper, auditService, cacheService);
        lenient().when(cacheService.getOrLoad(anyString(), eq(DictionaryView.class), any(Supplier.class), any(Duration.class)))
                .thenAnswer(invocation -> ((Supplier<DictionaryView>) invocation.getArgument(2)).get());
    }

    @Test
    void runtimeReturnsOnlyEnabledItems() {
        DictType type = type("user_status", 1);
        DictItem item = item(1L, "user_status", "1", "启用", 1);
        when(typeMapper.selectByCode("user_status")).thenReturn(type);
        when(itemMapper.selectByDictCode("user_status", false)).thenReturn(List.of(item));

        DictionaryView view = service.runtime("user_status");

        assertEquals("启用", view.items().get(0).itemLabel());
        verify(itemMapper).selectByDictCode("user_status", false);
    }

    @Test
    void disabledDictionaryIsNotReturnedByRuntimeEndpoint() {
        when(typeMapper.selectByCode("user_status")).thenReturn(type("user_status", 0));
        assertThrows(BizException.class, () -> service.runtime("user_status"));
    }

    @Test
    void duplicateDictionaryValueIsRejected() {
        when(typeMapper.selectByCode("job_status")).thenReturn(type("job_status", 1));
        when(itemMapper.countByValue("job_status", "DRAFT")).thenReturn(1);

        assertThrows(BizException.class, () -> service.createItem(
                "job_status",
                new DictItemRequest("DRAFT", "草稿", 1, 1, null),
                1L, "127.0.0.1", "test"));
        verify(itemMapper, never()).insert(any(DictItem.class));
    }

    @Test
    void createTypePersistsAndAuditsWithoutSensitiveInput() {
        DictTypeRequest request = new DictTypeRequest("delivery_status", "投递状态", "测试字典");
        when(typeMapper.selectByCode("delivery_status")).thenReturn(null);

        DictionaryView result = service.createType(
                request, 9L, "127.0.0.1", "test");

        assertEquals("delivery_status", result.dictCode());
        verify(typeMapper).insert(any(DictType.class));
        verify(auditService).record(
                eq(9L), eq("DICT_TYPE_CREATED"), eq("DICTIONARY"), any(),
                any(), eq("127.0.0.1"), eq("test"));
    }

    private DictType type(String code, int status) {
        DictType type = new DictType();
        type.setId(1L);
        type.setDictCode(code);
        type.setDictName(code);
        type.setStatus(status);
        return type;
    }

    private DictItem item(Long id, String code, String value, String label, int status) {
        DictItem item = new DictItem();
        item.setId(id);
        item.setDictCode(code);
        item.setItemValue(value);
        item.setItemLabel(label);
        item.setSortNo(1);
        item.setStatus(status);
        return item;
    }
}
