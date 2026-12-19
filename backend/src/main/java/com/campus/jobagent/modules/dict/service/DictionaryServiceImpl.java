package com.campus.jobagent.modules.dict.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.common.redis.RedisCacheKeys;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.dict.dto.DictItemRequest;
import com.campus.jobagent.modules.dict.dto.DictTypeRequest;
import com.campus.jobagent.modules.dict.entity.DictItem;
import com.campus.jobagent.modules.dict.entity.DictType;
import com.campus.jobagent.modules.dict.mapper.DictItemMapper;
import com.campus.jobagent.modules.dict.mapper.DictTypeMapper;
import com.campus.jobagent.modules.dict.mapper.projection.DictTypeRow;
import com.campus.jobagent.modules.dict.vo.DictionaryItemView;
import com.campus.jobagent.modules.dict.vo.DictionaryTypeView;
import com.campus.jobagent.modules.dict.vo.DictionaryView;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class DictionaryServiceImpl implements DictionaryService {

    private static final Duration DICT_TTL = Duration.ofMinutes(30);

    private final DictTypeMapper typeMapper;
    private final DictItemMapper itemMapper;
    private final AuthAuditService auditService;
    private final RedisCacheService cacheService;

    public DictionaryServiceImpl(DictTypeMapper typeMapper, DictItemMapper itemMapper,
                                 AuthAuditService auditService, RedisCacheService cacheService) {
        this.typeMapper = typeMapper;
        this.itemMapper = itemMapper;
        this.auditService = auditService;
        this.cacheService = cacheService;
    }

    @Override
    @Transactional(readOnly = true)
    public DictionaryView runtime(String dictCode) {
        return cacheService.getOrLoad(
                RedisCacheKeys.dictRuntime(dictCode),
                DictionaryView.class,
                () -> loadRuntime(dictCode),
                DICT_TTL);
    }

    private DictionaryView loadRuntime(String dictCode) {
        DictType type = requireType(dictCode);
        if (!Integer.valueOf(1).equals(type.getStatus())) {
            throw new BizException(ResultCode.NOT_FOUND, "字典不存在或已停用");
        }
        return toView(type, itemMapper.selectByDictCode(dictCode, false));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<DictionaryTypeView> page(Integer page, Integer size,
                                                String keyword, Integer status) {
        long pageNo = page == null ? 1 : Math.max(1, page);
        long pageSize = size == null ? 10 : Math.min(200, Math.max(1, size));
        IPage<DictTypeRow> result = typeMapper.selectTypePage(
                new Page<>(pageNo, pageSize), trimToNull(keyword), status);
        return new PageResult<>(
                result.getRecords().stream().map(this::toTypeView).toList(),
                result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional
    public DictionaryView createType(DictTypeRequest request, Long operatorUserId,
                                     String ipAddress, String userAgent) {
        String code = request.dictCode().trim();
        if (typeMapper.selectByCode(code) != null) {
            throw new BizException(ResultCode.CONFLICT, "字典编码已存在");
        }
        DictType type = new DictType();
        type.setDictCode(code);
        type.setDictName(request.dictName().trim());
        type.setDescription(trimToNull(request.description()));
        type.setStatus(1);
        try {
            typeMapper.insert(type);
        } catch (DataIntegrityViolationException exception) {
            throw new BizException(ResultCode.CONFLICT, "字典编码已存在");
        }
        audit(operatorUserId, "DICT_TYPE_CREATED", type.getId(),
                Map.of("dictCode", code), ipAddress, userAgent);
        evictDictCache(code);
        return toView(type, List.of());
    }

    @Override
    @Transactional
    public DictionaryView updateType(String dictCode, DictTypeRequest request, Long operatorUserId,
                                     String ipAddress, String userAgent) {
        DictType type = requireType(dictCode);
        if (!type.getDictCode().equals(request.dictCode().trim())) {
            throw new BizException(ResultCode.PARAM_INVALID, "字典编码创建后不允许修改");
        }
        type.setDictName(request.dictName().trim());
        type.setDescription(trimToNull(request.description()));
        typeMapper.updateById(type);
        audit(operatorUserId, "DICT_TYPE_UPDATED", type.getId(),
                Map.of("dictCode", type.getDictCode()), ipAddress, userAgent);
        evictDictCache(type.getDictCode());
        return toView(type, itemMapper.selectByDictCode(type.getDictCode(), true));
    }

    @Override
    @Transactional
    public DictionaryView updateTypeStatus(String dictCode, Integer status, Long operatorUserId,
                                           String ipAddress, String userAgent) {
        DictType type = requireType(dictCode);
        type.setStatus(status);
        typeMapper.updateById(type);
        audit(operatorUserId, "DICT_TYPE_STATUS_UPDATED", type.getId(),
                Map.of("dictCode", type.getDictCode(), "status", status), ipAddress, userAgent);
        evictDictCache(type.getDictCode());
        return toView(type, itemMapper.selectByDictCode(type.getDictCode(), true));
    }

    @Override
    @Transactional(readOnly = true)
    public DictionaryView items(String dictCode, boolean includeDisabled) {
        return cacheService.getOrLoad(
                RedisCacheKeys.dictItems(dictCode, includeDisabled),
                DictionaryView.class,
                () -> loadItems(dictCode, includeDisabled),
                DICT_TTL);
    }

    private DictionaryView loadItems(String dictCode, boolean includeDisabled) {
        DictType type = requireType(dictCode);
        return toView(type, itemMapper.selectByDictCode(dictCode, includeDisabled));
    }

    @Override
    @Transactional
    public DictionaryView createItem(String dictCode, DictItemRequest request, Long operatorUserId,
                                     String ipAddress, String userAgent) {
        DictType type = requireType(dictCode);
        if (itemMapper.countByValue(dictCode, request.itemValue().trim()) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该字典值已存在");
        }
        DictItem item = new DictItem();
        item.setDictCode(dictCode);
        applyItem(item, request);
        itemMapper.insert(item);
        audit(operatorUserId, "DICT_ITEM_CREATED", item.getId(),
                Map.of("dictCode", dictCode, "itemValue", item.getItemValue()),
                ipAddress, userAgent);
        evictDictCache(dictCode);
        return toView(type, itemMapper.selectByDictCode(dictCode, true));
    }

    @Override
    @Transactional
    public DictionaryView updateItem(Long id, DictItemRequest request, Long operatorUserId,
                                     String ipAddress, String userAgent) {
        DictItem item = requireItem(id);
        String newValue = request.itemValue().trim();
        if (!item.getItemValue().equals(newValue)
                && itemMapper.countByValue(item.getDictCode(), newValue) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该字典值已存在");
        }
        applyItem(item, request);
        itemMapper.updateById(item);
        audit(operatorUserId, "DICT_ITEM_UPDATED", item.getId(),
                Map.of("dictCode", item.getDictCode(), "itemValue", item.getItemValue()),
                ipAddress, userAgent);
        evictDictCache(item.getDictCode());
        return items(item.getDictCode(), true);
    }

    @Override
    @Transactional
    public void deleteItem(Long id, Long operatorUserId, String ipAddress, String userAgent) {
        DictItem item = requireItem(id);
        itemMapper.deletePhysical(id);
        audit(operatorUserId, "DICT_ITEM_DELETED", id,
                Map.of("dictCode", item.getDictCode(), "itemValue", item.getItemValue()),
                ipAddress, userAgent);
        evictDictCache(item.getDictCode());
    }

    private void applyItem(DictItem item, DictItemRequest request) {
        item.setItemValue(request.itemValue().trim());
        item.setItemLabel(request.itemLabel().trim());
        item.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        item.setStatus(request.status() == null ? 1 : request.status());
        item.setRemark(trimToNull(request.remark()));
    }

    private DictType requireType(String dictCode) {
        if (!StringUtils.hasText(dictCode) || dictCode.length() > 100) {
            throw new BizException(ResultCode.PARAM_INVALID, "字典编码不正确");
        }
        DictType type = typeMapper.selectByCode(dictCode.trim());
        if (type == null) {
            throw new BizException(ResultCode.NOT_FOUND, "字典不存在");
        }
        return type;
    }

    private DictItem requireItem(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "字典项 ID 不正确");
        }
        DictItem item = itemMapper.selectById(id);
        if (item == null) {
            throw new BizException(ResultCode.NOT_FOUND, "字典项不存在");
        }
        return item;
    }

    private DictionaryView toView(DictType type, List<DictItem> items) {
        return new DictionaryView(
                type.getDictCode(), type.getDictName(), type.getDescription(), type.getStatus(),
                items.stream().map(item -> new DictionaryItemView(
                        item.getId(), item.getDictCode(), item.getItemValue(), item.getItemLabel(),
                        item.getSortNo(), item.getStatus(), item.getRemark())).toList());
    }

    private DictionaryTypeView toTypeView(DictTypeRow row) {
        return new DictionaryTypeView(
                row.getId(), row.getDictCode(), row.getDictName(), row.getDescription(),
                row.getStatus(), row.getItemCount() == null ? 0L : row.getItemCount());
    }

    private void audit(Long operatorUserId, String type, Long targetId, Map<String, Object> details,
                       String ipAddress, String userAgent) {
        auditService.record(operatorUserId, type, "DICTIONARY", targetId, details, ipAddress, userAgent);
    }

    private void evictDictCache(String dictCode) {
        cacheService.evict(RedisCacheKeys.dictRuntime(dictCode));
        cacheService.evictByPrefix(RedisCacheKeys.dictItemsPrefix(dictCode));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
