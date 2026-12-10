import { http } from './http'

import type { PermissionTreeNode } from '@/types/permission'
import type { PermissionType } from '@/types/role'

export const permissionsApi = {
  tree(permissionType?: PermissionType) {
    return http.get<PermissionTreeNode[]>('/permissions/tree', {
      params: permissionType ? { permissionType } : undefined
    })
  }
}
