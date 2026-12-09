export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface HealthData {
  status: string
  service: string
  version: string
  time: string
}

export interface LoginUser {
  userId: number
  username: string
  realName?: string
  roleCode: string
}
