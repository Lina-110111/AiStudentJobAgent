package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.enums.PermissionType;
import com.campus.jobagent.modules.user.mapper.PermissionReadMapper;
import com.campus.jobagent.modules.user.mapper.projection.PermissionReadRow;
import com.campus.jobagent.modules.user.vo.PermissionTreeNodeView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionTreeServiceImplTest {

    @Mock
    private PermissionReadMapper permissionReadMapper;

    private PermissionTreeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PermissionTreeServiceImpl(permissionReadMapper);
    }

    @Test
    void buildsNormalMultiLevelTreeAndSortsChildren() {
        PermissionReadRow root = row(1L, null, "root", "MENU", 10);
        PermissionReadRow page = row(2L, 1L, "page", "PAGE", 20);
        PermissionReadRow apiLate =
                row(4L, 2L, "api-late", "API", 30);
        PermissionReadRow apiEarly =
                row(3L, 2L, "api-early", "API", 10);
        when(permissionReadMapper.selectForTree(null))
                .thenReturn(List.of(root, page, apiLate, apiEarly));

        List<PermissionTreeNodeView> tree = service.getTree(null);

        assertEquals(1, tree.size());
        assertEquals("page", tree.get(0).children().get(0).permissionCode());
        assertEquals(
                List.of("api-early", "api-late"),
                tree.get(0).children().get(0).children().stream()
                        .map(PermissionTreeNodeView::permissionCode)
                        .toList());
    }

    @Test
    void invalidParentBecomesRootAndIsMarked() {
        PermissionReadRow orphan =
                row(2L, 99L, "orphan", "PAGE", 10);
        when(permissionReadMapper.selectForTree(null))
                .thenReturn(List.of(orphan));

        List<PermissionTreeNodeView> tree = service.getTree(null);

        assertEquals(1, tree.size());
        assertTrue(tree.get(0).parentMissing());
        assertFalse(tree.get(0).cycleDetected());
    }

    @Test
    void cyclesAreBrokenAndReported() {
        PermissionReadRow first = row(1L, 2L, "first", "MENU", 10);
        PermissionReadRow second = row(2L, 1L, "second", "PAGE", 20);
        when(permissionReadMapper.selectForTree(null))
                .thenReturn(List.of(first, second));

        List<PermissionTreeNodeView> tree = service.getTree(null);

        assertEquals(1, tree.size());
        assertTrue(tree.get(0).cycleDetected());
        assertEquals(1, tree.get(0).children().size());
        assertTrue(tree.get(0).children().get(0).cycleDetected());
    }

    @Test
    void duplicateNodesAreDeduplicated() {
        PermissionReadRow duplicate =
                row(1L, null, "root", "MENU", 10);
        when(permissionReadMapper.selectForTree(null))
                .thenReturn(List.of(duplicate, duplicate));

        assertEquals(1, service.getTree(null).size());
    }

    @Test
    void permissionTypeFilterIsPassedToMapper() {
        when(permissionReadMapper.selectForTree("API"))
                .thenReturn(List.of(row(1L, null, "api", "API", 10)));

        List<PermissionTreeNodeView> tree = service.getTree(PermissionType.API);

        assertEquals("API", tree.get(0).permissionType());
        verify(permissionReadMapper).selectForTree("API");
    }

    @Test
    void multipleRootsAreOrderedByPermissionTypeThenSort() {
        PermissionReadRow data = row(3L, null, "data", "DATA", 10);
        PermissionReadRow menu = row(1L, null, "menu", "MENU", 20);
        PermissionReadRow page = row(2L, null, "page", "PAGE", 10);
        when(permissionReadMapper.selectForTree(null))
                .thenReturn(List.of(data, page, menu));

        assertEquals(
                List.of("menu", "page", "data"),
                service.getTree(null).stream()
                        .map(PermissionTreeNodeView::permissionCode)
                        .toList());
    }

    private PermissionReadRow row(
            Long id,
            Long parentId,
            String code,
            String type,
            Integer sortNo) {
        PermissionReadRow row = new PermissionReadRow();
        row.setId(id);
        row.setParentId(parentId);
        row.setPermissionCode(code);
        row.setPermissionName(code);
        row.setPermissionType(type);
        row.setSortNo(sortNo);
        row.setStatus(1);
        return row;
    }
}
