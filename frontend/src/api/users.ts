import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  AdminUserUpdatePayload,
  LoginLog,
  OperationLog,
  PasswordResetResult,
  SelfProfileUpdatePayload,
  UserDetail,
  UserListItem,
  UserPageQuery,
  UserProfile
} from '@/types/user'

export const usersApi = {
  page(params: UserPageQuery) {
    return http.get<PageResult<UserListItem>>('/users/page', { params })
  },
  detail(userId: number) {
    return http.get<UserDetail>(`/users/${userId}`)
  },
  update(userId: number, payload: AdminUserUpdatePayload) {
    return http.put<UserDetail>(`/users/${userId}`, payload)
  },
  updateStatus(userId: number, status: number) {
    return http.put<void>(`/users/${userId}/status`, { status })
  },
  resetPassword(userId: number) {
    return http.post<PasswordResetResult>(`/users/${userId}/password-reset`)
  },
  profile() {
    return http.get<UserProfile>('/users/profile')
  },
  updateProfile(payload: SelfProfileUpdatePayload) {
    return http.put<UserProfile>('/users/profile', payload)
  },
  loginLogs(userId: number, page: number, size: number) {
    return http.get<PageResult<LoginLog>>(`/users/${userId}/login-logs`, {
      params: { page, size }
    })
  },
  operationLogs(userId: number, page: number, size: number) {
    return http.get<PageResult<OperationLog>>(`/users/${userId}/operation-logs`, {
      params: { page, size }
    })
  }
}
