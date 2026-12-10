import { http } from './http'

import type {
  CaptchaChallenge,
  CaptchaPayload,
  ChangePasswordPayload,
  CurrentUser,
  EmailCodeIssueResult,
  EmailCodePayload,
  LoginPayload,
  LoginResult,
  RegisterPayload,
  RegisterResult
} from '@/types/auth'

export const authApi = {
  captcha(payload: CaptchaPayload) {
    return http.post<CaptchaChallenge>('/auth/captcha', payload)
  },
  emailCode(payload: EmailCodePayload) {
    return http.post<EmailCodeIssueResult>('/auth/email-code', payload)
  },
  register(payload: RegisterPayload) {
    return http.post<RegisterResult>('/auth/register', payload)
  },
  login(payload: LoginPayload) {
    return http.post<LoginResult>('/auth/login', payload)
  },
  logout() {
    return http.post<void>('/auth/logout')
  },
  me() {
    return http.get<CurrentUser>('/auth/me')
  },
  changePassword(payload: ChangePasswordPayload) {
    return http.put<void>('/auth/password', payload)
  }
}
