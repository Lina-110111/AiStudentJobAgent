import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  RoleDetail,
  RoleListItem,
  RolePageQuery,
  RolePermissions
} from '@/types/role'

export const rolesApi = {
  page(params: RolePageQuery) {
    return http.get<PageResult<RoleListItem>>('/roles/page', { params })
  },
  detail(roleId: number) {
    return http.get<RoleDetail>(`/roles/${roleId}`)
  },
  permissions(roleCode: string) {
    return http.get<RolePermissions>(
      `/roles/${encodeURIComponent(roleCode)}/permissions`
    )
  },
  replacePermissions(roleCode: string, permissionIds: number[]) {
    return http.put<RolePermissions>(
      `/roles/${encodeURIComponent(roleCode)}/permissions`,
      { permissionIds }
    )
  },
  addPermission(roleCode: string, permissionCode: string) {
    return http.post<RolePermissions>(
      `/roles/${encodeURIComponent(roleCode)}/permissions/${encodeURIComponent(permissionCode)}`
    )
  },
  removePermission(roleCode: string, permissionCode: string) {
    return http.delete<RolePermissions>(
      `/roles/${encodeURIComponent(roleCode)}/permissions/${encodeURIComponent(permissionCode)}`
    )
  }
}
