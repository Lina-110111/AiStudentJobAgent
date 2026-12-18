import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  AdminUserCreated,
  AdminUserUpdatePayload,
  InvitationAcceptPayload,
  InvitationAcceptResult,
  LoginLog,
  NonStudentUserPayload,
  OperationLog,
  PasswordResetResult,
  SelfProfileUpdatePayload,
  UserDataScopePayload,
  UserDetail,
  UserInvitationResult,
  UserListItem,
  UserPageQuery,
  UserProfile,
  UserScopeOptions
} from '@/types/user'

export const usersApi = {
  create(payload: NonStudentUserPayload) {
    return http.post<AdminUserCreated>('/users', payload)
  },
  invite(payload: NonStudentUserPayload) {
    return http.post<UserInvitationResult>('/users/invitations', payload)
  },
  acceptInvitation(payload: InvitationAcceptPayload) {
    return http.post<InvitationAcceptResult>('/auth/invitations/accept', payload)
  },
  assignRoles(userId: number, roleCodes: string[]) {
    return http.put<UserDetail>(`/users/${userId}/roles`, { roleCodes })
  },
  updateDataScope(userId: number, payload: UserDataScopePayload) {
    return http.put<UserDetail>(`/users/${userId}/data-scope`, payload)
  },
  scopeOptions() {
    return http.get<UserScopeOptions>('/users/scope-options')
  },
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
