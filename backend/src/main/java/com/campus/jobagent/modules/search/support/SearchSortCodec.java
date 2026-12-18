package com.campus.jobagent.modules.search.support;

import co.elastic.clients.elasticsearch._types.FieldValue;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * ES 排序值（FieldValue）与前端可传递的原始值列表之间的转换，用于 search_after 深分页。
 */
public final class SearchSortCodec {

    private SearchSortCodec() {
    }

    public static List<Object> toRaw(List<FieldValue> sort) {
        if (sort == null || sort.isEmpty()) {
            return null;
        }
        List<Object> out = new ArrayList<>(sort.size());
        for (FieldValue fv : sort) {
            if (fv == null || fv.isNull()) {
                out.add(null);
            } else if (fv.isDouble()) {
                out.add(fv.doubleValue());
            } else if (fv.isLong()) {
                out.add(fv.longValue());
            } else if (fv.isBoolean()) {
                out.add(fv.booleanValue());
            } else if (fv.isString()) {
                out.add(fv.stringValue());
            } else if (fv.isAny()) {
                // ES 反序列化回来的排序值可能是 Any（JsonData）变体，按 JSON 语义还原为 Java 对象
                out.add(fv.anyValue().to(Object.class));
            } else {
                out.add(null);
            }
        }
        return out;
    }

    public static List<FieldValue> fromRaw(List<Object> raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        List<FieldValue> out = new ArrayList<>(raw.size());
        for (Object o : raw) {
            if (o == null) {
                out.add(FieldValue.NULL);
            } else if (o instanceof Double d) {
                // 显式拆箱：传基本类型才会命中 of(double)，否则装箱 Double 会落到 of(Object)→Any 变体
                out.add(FieldValue.of(d.doubleValue()));
            } else if (o instanceof Number n) {
                out.add(FieldValue.of(n.longValue()));
            } else if (o instanceof Boolean b) {
                out.add(FieldValue.of(b.booleanValue()));
            } else {
                out.add(FieldValue.of(String.valueOf(o)));
            }
        }
        return out;
    }

    public static List<FieldValue> parseSearchAfter(ObjectMapper mapper, String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            List<Object> raw = mapper.readValue(json, new TypeReference<List<Object>>() {
            });
            return fromRaw(raw);
        } catch (Exception ex) {
            return null;
        }
    }
}
