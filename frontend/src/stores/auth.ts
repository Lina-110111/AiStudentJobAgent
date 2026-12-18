import { defineStore } from 'pinia'

import { authApi } from '@/api/auth'
import type {
  ChangePasswordPayload,
  CurrentUser,
  LoginPayload,
  LoginResult,
  LoginUser,
  MenuNode,
  StudentProfile
} from '@/types/auth'
import { clearToken, getToken, setToken } from '@/utils/token'

interface AuthState {
  token: string
  user: LoginUser | null
  roles: string[]
  permissions: string[]
  menuPermissions: string[]
  menus: MenuNode[]
  emailVerified: boolean
  studentProfile: StudentProfile | null
  loaded: boolean
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    token: getToken(),
    user: null,
    roles: [],
    permissions: [],
    menuPermissions: [],
    menus: [],
    emailVerified: false,
    studentProfile: null,
    loaded: false
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    primaryRole: (state) => state.roles[0] ?? '',
    hasPermission: (state) => (permission: string) =>
      state.permissions.includes(permission),
    hasAnyPermission: (state) => (permissions: string[]) =>
      permissions.some((permission) => state.permissions.includes(permission)),
    hasRole: (state) => (roleCode: string) => state.roles.includes(roleCode)
  },
  actions: {
    setSession(token: string) {
      this.token = token
      setToken(token)
      this.user = null
      this.roles = []
      this.permissions = []
      this.menuPermissions = []
      this.menus = []
      this.emailVerified = false
      this.studentProfile = null
      this.loaded = false
    },
    applyCurrentUser(currentUser: CurrentUser) {
      this.user = currentUser.user
      this.roles = currentUser.roles
      this.permissions = currentUser.permissions
      this.menuPermissions = currentUser.menuPermissions
      this.menus = currentUser.menus ?? []
      this.emailVerified = currentUser.emailVerified
      this.studentProfile = currentUser.studentProfile ?? null
      this.loaded = true
    },
    async loadCurrentUser() {
      const currentUser = await authApi.me()
      this.applyCurrentUser(currentUser)
      return currentUser
    },
    async ensureUser() {
      if (!this.token) {
        return false
      }
      if (this.loaded && this.user) {
        return true
      }
      try {
        await this.loadCurrentUser()
        return true
      } catch {
        this.clearSession()
        return false
      }
    },
    async login(payload: LoginPayload): Promise<LoginResult> {
      const result = await authApi.login(payload)
      this.setSession(result.accessToken)
      try {
        await this.loadCurrentUser()
      } catch (error) {
        this.clearSession()
        throw error
      }
      return result
    },
    async refreshUser() {
      return this.loadCurrentUser()
    },
    async changePassword(payload: ChangePasswordPayload) {
      await authApi.changePassword(payload)
      this.clearSession()
    },
    clearSession() {
      this.token = ''
      this.user = null
      this.roles = []
      this.permissions = []
      this.menuPermissions = []
      this.menus = []
      this.emailVerified = false
      this.studentProfile = null
      this.loaded = false
      clearToken()
    },
    async logout() {
      try {
        if (this.token) {
          await authApi.logout()
        }
      } finally {
        this.clearSession()
      }
    }
  }
})
