export type PermissionType = 'MENU' | 'PAGE' | 'BUTTON' | 'API' | 'DATA'

export interface RoleListItem {
  roleId: number
  roleCode: string
  roleName: string
  description?: string | null
  status: number
  permissionCount: number
  userCount: number
}

export type RoleDetail = RoleListItem

export interface RolePermissionItem {
  permissionId: number
  permissionCode: string
  permissionName: string
  permissionType: PermissionType
  parentId?: number | null
  resourcePath?: string | null
  httpMethod?: string | null
  sortNo: number
  status: number
}

export interface RolePermissions {
  roleId: number
  roleCode: string
  roleName: string
  permissions: RolePermissionItem[]
  permissionsByType: Record<PermissionType, RolePermissionItem[]>
}

export interface RolePageQuery {
  page: number
  size: number
  keyword?: string
  status?: number
}
