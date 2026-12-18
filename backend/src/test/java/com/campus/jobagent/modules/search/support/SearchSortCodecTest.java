package com.campus.jobagent.modules.search.support;

import co.elastic.clients.elasticsearch._types.FieldValue;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class SearchSortCodecTest {

    @Test
    void roundTripKeepsDoubleAndLongDistinct() {
        List<FieldValue> fv = List.of(FieldValue.of(1.5), FieldValue.of(42L));
        List<Object> raw = SearchSortCodec.toRaw(fv);
        assertEquals(1.5, raw.get(0));
        assertEquals(42L, raw.get(1));

        List<FieldValue> back = SearchSortCodec.fromRaw(raw);
        assertEquals(1.5, back.get(0).doubleValue());
        assertEquals(42L, back.get(1).longValue());
    }

    @Test
    void preservesWholeDoubleAsDoubleNotLong() {
        // 相关分 1.0 必须保持为 double，否则 search_after 比较会出错
        List<FieldValue> back = SearchSortCodec.fromRaw(List.of(1.0, 7));
        assertEquals(1.0, back.get(0).doubleValue());
        assertEquals(7L, back.get(1).longValue());
    }

    @Test
    void parseSearchAfterFromJsonArray() {
        List<FieldValue> parsed = SearchSortCodec.parseSearchAfter(new ObjectMapper(), "[1.5, 42]");
        assertNotNull(parsed);
        assertEquals(2, parsed.size());
        assertEquals(1.5, parsed.get(0).doubleValue());
        assertEquals(42L, parsed.get(1).longValue());
    }

    @Test
    void parseInvalidOrBlankReturnsNull() {
        ObjectMapper mapper = new ObjectMapper();
        assertNull(SearchSortCodec.parseSearchAfter(mapper, "not-json"));
        assertNull(SearchSortCodec.parseSearchAfter(mapper, null));
        assertNull(SearchSortCodec.parseSearchAfter(mapper, "   "));
    }

    @Test
    void emptySortBecomesNull() {
        assertNull(SearchSortCodec.toRaw(List.of()));
        assertNull(SearchSortCodec.fromRaw(List.of()));
    }
}
