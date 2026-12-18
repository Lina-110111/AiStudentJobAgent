import type { StudentProfile } from './auth'

export interface RoleSummary {
  roleId: number
  roleCode: string
  roleName: string
}

export interface UserListItem {
  userId: number
  username: string
  realName: string
  phone?: string | null
  email?: string | null
  status: number
  createdAt: string
  roles: RoleSummary[]
}

export interface UserDataScope {
  studentClassId?: number | null
  studentCollegeId?: number | null
  managedClassIds: number[]
  managedCollegeIds: number[]
  companyIds: number[]
}

export interface UserDetail extends UserListItem {
  emailVerifiedAt?: string | null
  mustChangePassword: boolean
  studentProfile?: StudentProfile | null
  dataScope: UserDataScope
}

export interface UserProfile {
  user: {
    userId: number
    username: string
    realName: string
    phone?: string | null
    email?: string | null
    emailVerifiedAt?: string | null
    status: number
    mustChangePassword: boolean
  }
  roles: RoleSummary[]
  studentProfile?: StudentProfile | null
}

export interface UserPageQuery {
  page: number
  size: number
  username?: string
  realName?: string
  email?: string
  phone?: string
  roleCode?: string
  status?: number
}

export interface AdminUserUpdatePayload {
  realName: string
  phone?: string
  studentNo?: string
  classId?: number
  education?: string
  graduationYear?: number
  skills?: string
  jobIntention?: string
}

export interface SelfProfileUpdatePayload {
  realName: string
  phone?: string
  education?: string
  graduationYear?: number
  skills?: string
  jobIntention?: string
}

export interface LoginLog {
  id: number
  userId?: number | null
  result: string
  failureReason?: string | null
  ipAddress?: string | null
  userAgent?: string | null
  createdAt: string
}

export interface OperationLog {
  id: number
  operatorUserId: number
  operationType: string
  targetType: string
  targetId?: number | null
  detailJson?: string | null
  ipAddress?: string | null
  userAgent?: string | null
  createdAt: string
}

export interface PasswordResetResult {
  userId: number
  temporaryPassword: string
  mustChangePassword: boolean
  revokedSessionCount: number
}

export interface NonStudentUserPayload {
  username: string
  realName: string
  phone?: string
  email?: string
  roleCodes: string[]
}

export interface AdminUserCreated {
  userId: number
  username: string
  roleCodes: string[]
  temporaryPassword: string
  mustChangePassword: boolean
}

export interface UserInvitationResult {
  userId: number
  username: string
  roleCodes: string[]
  invitationToken: string
  expiresAt: string
}

export interface InvitationAcceptPayload {
  token: string
  newPassword: string
}

export interface InvitationAcceptResult {
  userId: number
  username: string
  status: number
  roleCodes: string[]
}

export interface UserDataScopePayload {
  managedClassIds: number[]
  managedCollegeIds: number[]
  companyIds: number[]
}

export interface ScopeOption {
  id: number
  name: string
}

export interface UserScopeOptions {
  classes: ScopeOption[]
  colleges: ScopeOption[]
  companies: ScopeOption[]
}
