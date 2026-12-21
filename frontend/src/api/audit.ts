import { http } from './http'

import type {
  LoginLogQueryParams,
  LoginLogRow,
  LoginLogSummary,
  OperationLogQueryParams,
  OperationLogRow,
  OperationLogSummary,
  SecurityEventQueryParams,
  SecuritySummary
} from '@/types/audit'
import type { PageResult } from '@/types/api'

export const auditApi = {
  page(params: OperationLogQueryParams) {
    return http.get<PageResult<OperationLogRow>>('/audit/operation-logs', { params })
  },
  summary() {
    return http.get<OperationLogSummary>('/audit/operation-logs/summary')
  },
  loginPage(params: LoginLogQueryParams) {
    return http.get<PageResult<LoginLogRow>>('/audit/login-logs', { params })
  },
  loginSummary() {
    return http.get<LoginLogSummary>('/audit/login-logs/summary')
  }
}

/** 安全日志（成员2：/admin/auth-logs，仅院系管理员；接口路径与库里的权限行一致） */
export const securityLogApi = {
  loginAudit(params: SecurityEventQueryParams) {
    return http.get<PageResult<LoginLogRow>>('/auth/logs/login', { params })
  },
  failedOperations(params: SecurityEventQueryParams) {
    return http.get<PageResult<OperationLogRow>>('/auth/logs/operations', { params })
  },
  summary() {
    return http.get<SecuritySummary>('/auth/logs/summary')
  }
}
