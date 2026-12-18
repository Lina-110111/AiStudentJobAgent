export type CaptchaType = 'MATH' | 'SEQUENCE'
export type CaptchaScene = 'LOGIN' | 'REGISTER' | 'EMAIL_CODE' | 'PASSWORD_RESET'

export interface LoginUser {
  userId: number
  username: string
  realName?: string | null
  email?: string | null
  mustChangePassword: boolean
}

export interface LoginResult {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: LoginUser
  roles: string[]
}

export interface CaptchaSequenceOption {
  id: string
  accessibleName: string
  imageSvg: string
}

export interface CaptchaChallenge {
  challengeId: string
  challengeType: CaptchaType
  scene: CaptchaScene
  expiresAt: string
  prompt: string
  imageSvg?: string | null
  options: CaptchaSequenceOption[]
}

export interface EmailCodeIssueResult {
  emailCodeId: number
  expiresAt: string
  resendAfterSeconds: number
}

export interface RegisterResult {
  userId: number
  username: string
  email: string
  roles: string[]
  emailVerified: boolean
}

export interface StudentProfile {
  userId?: number
  studentNo: string
  classId: number
  education?: string | null
  graduationYear?: number | null
  skills?: string | null
  jobIntention?: string | null
}

export interface MenuNode {
  id: number
  code: string
  label: string
  path?: string | null
  permissionType: 'MENU' | 'PAGE'
  sortNo?: number | null
  children: MenuNode[]
}

export interface CurrentUser {
  user: LoginUser
  emailVerified: boolean
  roles: string[]
  permissions: string[]
  menuPermissions: string[]
  studentProfile?: StudentProfile | null
  menus: MenuNode[]
}

export interface LoginPayload {
  account: string
  password: string
  captchaChallengeId: string
  captchaAnswer: string
}

export interface CaptchaPayload {
  type: CaptchaType
  scene: CaptchaScene
}

export interface EmailCodePayload {
  email: string
  purpose: 'REGISTER'
  captchaChallengeId: string
  captchaAnswer: string
}

export interface RegisterPayload {
  username: string
  password: string
  realName: string
  email: string
  emailCode: string
  captchaChallengeId: string
  captchaAnswer: string
  phone?: string
  studentNo: string
  classId: number
  education?: string
  graduationYear?: number
  skills?: string
  jobIntention?: string
}

export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
}
