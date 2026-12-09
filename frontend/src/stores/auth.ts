import { defineStore } from 'pinia'

import type { LoginUser } from '@/types/api'
import { clearToken, getToken, setToken } from '@/utils/token'

interface AuthState {
  token: string
  user: LoginUser | null
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    token: getToken(),
    user: null
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    roleCode: (state) => state.user?.roleCode ?? ''
  },
  actions: {
    setSession(token: string, user?: LoginUser) {
      this.token = token
      setToken(token)
      if (user) {
        this.user = user
      }
    },
    setUser(user: LoginUser) {
      this.user = user
    },
    logout() {
      this.token = ''
      this.user = null
      clearToken()
    }
  }
})
