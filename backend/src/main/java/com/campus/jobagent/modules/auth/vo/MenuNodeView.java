package com.campus.jobagent.modules.auth.vo;

import java.util.List;

public record MenuNodeView(
        Long id,
        String code,
        String label,
        String path,
        String permissionType,
        Integer sortNo,
        List<MenuNodeView> children
) {
    public MenuNodeView {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
