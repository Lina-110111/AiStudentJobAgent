import type { PermissionType } from './role'

export interface PermissionTreeNode {
  id: number
  label: string
  permissionCode: string
  permissionName: string
  permissionType: PermissionType
  parentId?: number | null
  resourcePath?: string | null
  httpMethod?: string | null
  sortNo: number
  status: number
  parentMissing: boolean
  cycleDetected: boolean
  children: PermissionTreeNode[]
}
