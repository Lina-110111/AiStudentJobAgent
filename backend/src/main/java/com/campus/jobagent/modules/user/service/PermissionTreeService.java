package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.enums.PermissionType;
import com.campus.jobagent.modules.user.vo.PermissionTreeNodeView;

import java.util.List;

public interface PermissionTreeService {

    List<PermissionTreeNodeView> getTree(PermissionType permissionType);
}
