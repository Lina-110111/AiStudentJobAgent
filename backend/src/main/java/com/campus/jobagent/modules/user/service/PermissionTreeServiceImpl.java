package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.enums.PermissionType;
import com.campus.jobagent.modules.user.mapper.PermissionReadMapper;
import com.campus.jobagent.modules.user.mapper.projection.PermissionReadRow;
import com.campus.jobagent.modules.user.vo.PermissionTreeNodeView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PermissionTreeServiceImpl implements PermissionTreeService {

    private static final Map<String, Integer> TYPE_ORDER = Map.of(
            "MENU", 1,
            "PAGE", 2,
            "BUTTON", 3,
            "API", 4,
            "DATA", 5);

    private final PermissionReadMapper permissionReadMapper;

    public PermissionTreeServiceImpl(PermissionReadMapper permissionReadMapper) {
        this.permissionReadMapper = permissionReadMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionTreeNodeView> getTree(PermissionType permissionType) {
        List<PermissionReadRow> rows = permissionReadMapper.selectForTree(
                permissionType == null ? null : permissionType.name());
        return buildTree(rows);
    }

    private List<PermissionTreeNodeView> buildTree(List<PermissionReadRow> source) {
        Map<Long, PermissionReadRow> nodes = new LinkedHashMap<>();
        Set<String> codes = new HashSet<>();
        for (PermissionReadRow row : source) {
            if (row.getId() == null
                    || !codes.add(row.getPermissionCode())
                    || nodes.putIfAbsent(row.getId(), row) != null) {
                continue;
            }
        }
        if (nodes.isEmpty()) {
            return List.of();
        }
        Set<Long> nodeIds = nodes.keySet();

        Map<Long, List<PermissionReadRow>> childrenByParent = new HashMap<>();
        List<PermissionReadRow> roots = new ArrayList<>();
        for (PermissionReadRow node : nodes.values()) {
            Long parentId = node.getParentId();
            if (parentId == null
                    || parentId.equals(node.getId())
                    || !nodes.containsKey(parentId)) {
                roots.add(node);
            } else {
                childrenByParent.computeIfAbsent(parentId, ignored -> new ArrayList<>())
                        .add(node);
            }
        }
        Comparator<PermissionReadRow> comparator = Comparator
                .comparingInt((PermissionReadRow row) ->
                        TYPE_ORDER.getOrDefault(row.getPermissionType(), 99))
                .thenComparing(row -> row.getSortNo() == null
                        ? Integer.MAX_VALUE
                        : row.getSortNo())
                .thenComparing(PermissionReadRow::getId);
        roots.sort(comparator);
        childrenByParent.values().forEach(children -> children.sort(comparator));

        Set<Long> built = new LinkedHashSet<>();
        Set<Long> cycleNodes = new LinkedHashSet<>();
        List<MutableNode> rootNodes = new ArrayList<>();
        for (PermissionReadRow root : roots) {
            if (root.getParentId() != null
                    && root.getParentId().equals(root.getId())) {
                cycleNodes.add(root.getId());
            }
            MutableNode node = buildNode(
                    root,
                    childrenByParent,
                    built,
                    new HashSet<>(),
                    cycleNodes);
            if (node != null) {
                rootNodes.add(node);
            }
        }

        // Nodes not reachable from a valid root belong to one or more cycles.
        // Promote them to roots and break the back edge during traversal.
        for (PermissionReadRow row : nodes.values()) {
            if (!built.contains(row.getId())) {
                MutableNode node = buildNode(
                        row,
                        childrenByParent,
                        built,
                        new HashSet<>(),
                        cycleNodes);
                if (node != null) {
                    rootNodes.add(node);
                }
            }
        }
        rootNodes.sort(Comparator.comparing(node -> node.row, comparator));
        return rootNodes.stream()
                .map(node -> toView(node, cycleNodes, nodeIds))
                .toList();
    }

    private MutableNode buildNode(
            PermissionReadRow row,
            Map<Long, List<PermissionReadRow>> childrenByParent,
            Set<Long> built,
            Set<Long> path,
            Set<Long> cycleNodes) {
        if (!path.add(row.getId())) {
            cycleNodes.add(row.getId());
            return null;
        }
        MutableNode node = new MutableNode(row, new ArrayList<>());
        for (PermissionReadRow child :
                childrenByParent.getOrDefault(row.getId(), List.of())) {
            if (path.contains(child.getId())) {
                cycleNodes.add(row.getId());
                cycleNodes.add(child.getId());
                continue;
            }
            MutableNode childNode = buildNode(
                    child,
                    childrenByParent,
                    built,
                    path,
                    cycleNodes);
            if (childNode != null) {
                node.children.add(childNode);
            }
        }
        path.remove(row.getId());
        built.add(row.getId());
        return node;
    }

    private PermissionTreeNodeView toView(
            MutableNode node,
            Set<Long> cycleNodes,
            Set<Long> nodeIds) {
        PermissionReadRow row = node.row;
        Long parentId = row.getParentId();
        boolean parentMissing = parentId != null
                && (parentId.equals(row.getId())
                || !nodeIds.contains(parentId));
        return new PermissionTreeNodeView(
                row.getId(),
                row.getPermissionName(),
                row.getPermissionCode(),
                row.getPermissionName(),
                row.getPermissionType(),
                row.getParentId(),
                row.getResourcePath(),
                row.getHttpMethod(),
                row.getSortNo(),
                row.getStatus(),
                parentMissing,
                cycleNodes.contains(row.getId()),
                node.children.stream()
                        .map(child -> toView(child, cycleNodes, nodeIds))
                        .toList());
    }

    private static final class MutableNode {

        private final PermissionReadRow row;
        private final List<MutableNode> children;

        private MutableNode(PermissionReadRow row, List<MutableNode> children) {
            this.row = row;
            this.children = children;
        }
    }
}
