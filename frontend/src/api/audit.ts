import { http } from './http'

import type {
  LoginLogQueryParams,
  LoginLogRow,
  LoginLogSummary,
  OperationLogQueryParams,
  OperationLogRow,
  OperationLogSummary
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
