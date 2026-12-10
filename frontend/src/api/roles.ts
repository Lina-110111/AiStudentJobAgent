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
  }
}
