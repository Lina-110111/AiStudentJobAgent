/** 操作日志中心（成员2：文件安全与日志） */

export interface OperationLogRow {
  id: number
  operatorUserId: number | null
  operatorUsername: string | null
  operatorName: string | null
  operationType: string
  targetType: string
  targetId: number | null
  module: string | null
  action: string | null
  description: string | null
  /** detail_json 里的 success 原文：true / false */
  successText: string | null
  costMs: number | null
  traceId: string | null
  method: string | null
  errorMessage: string | null
  detailJson: string | null
  ipAddress: string | null
  userAgent: string | null
  createdAt: string
}

export interface OperationLogSummary {
  totalAll: number
  todayTotal: number
  todayFailed: number
  todayAvgCostMs: number | null
}

export interface OperationLogQueryParams {
  page: number
  size: number
  operatorUserId?: number
  operationType?: string
  targetType?: string
  result?: string
  keyword?: string
  startTime?: string
  endTime?: string
}

/** 登录日志（同一套可见范围：管理员/辅导员全量，HR/学生仅本人） */
export interface LoginLogRow {
  id: number
  userId: number | null
  username: string | null
  realName: string | null
  /** SUCCESS / FAILURE */
  result: string
  /** 失败原因枚举名，如 INVALID_CREDENTIALS */
  failureReason: string | null
  ipAddress: string | null
  userAgent: string | null
  createdAt: string
}

export interface LoginLogSummary {
  totalAll: number
  todayTotal: number
  todayFailed: number
  todayDistinctUsers: number
}

export interface LoginLogQueryParams {
  page: number
  size: number
  userId?: number
  result?: string
  keyword?: string
  startTime?: string
  endTime?: string
}

/** 安全日志（成员2：/admin/auth-logs，仅院系管理员） */
export interface SecurityEventQueryParams {
  page: number
  size: number
  result?: string
  failureReason?: string
  ipAddress?: string
  keyword?: string
  startTime?: string
  endTime?: string
}

export interface SecuritySummary {
  todaySuccess: number
  todayFailed: number
  todayDistinctAccounts: number
  todayFailedOperations: number
  failureReasons: { reason: string | null; count: number }[]
  suspiciousIps: { ipAddress: string | null; failedCount: number; accountCount: number }[]
}
