import { defineStore } from 'pinia'
import { api, ApiError } from '@/api/client'
import type { LoginResponse, MeResponse, SecurityWarnings, SessionState, User } from '@/api/types'

interface AuthState {
  user: User | null
  sessionState: SessionState
  warnings: SecurityWarnings
  initialized: boolean
  error: string
  lockoutSeconds: number
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    user: null,
    sessionState: 'ACTIVE',
    warnings: {singleOperatorModeEnabled: false},
    initialized: false,
    error: '',
    lockoutSeconds: 0
  }),
  getters: {
    isAuthenticated: (state) => state.user !== null,
    isAdmin: (state) => state.user?.role === 'ADMIN',
    singleOperatorEnabled: (state) => state.warnings.singleOperatorModeEnabled
  },
  actions: {
    apply(response: LoginResponse | MeResponse) {
      this.user = response.user
      this.sessionState = 'state' in response ? response.state : response.sessionState
      this.warnings = response.securityWarnings
      this.error = ''
    },
    async bootstrap() {
      if (this.initialized) {
        return
      }
      try {
        await api.csrf()
        const me = await api.me()
        this.apply(me)
      } catch (error) {
        if (!(error instanceof ApiError) || error.status !== 401) {
          this.error = error instanceof Error ? error.message : 'Unable to contact the server'
        }
        this.user = null
      } finally {
        this.initialized = true
      }
    },
    async login(email: string, password: string) {
      this.error = ''
      this.lockoutSeconds = 0
      try {
        const response = await api.login(email, password)
        this.apply(response)
        return response
      } catch (error) {
        if (error instanceof ApiError && error.status === 429) {
          this.lockoutSeconds = 900
        }
        this.error = error instanceof Error ? error.message : 'Sign-in failed'
        throw error
      }
    },
    async changePassword(currentPassword: string, newPassword: string, confirmPassword: string) {
      const response = await api.changePassword(currentPassword, newPassword, confirmPassword)
      this.apply(response)
      return response
    },
    async verifyMfa(code: string) {
      const response = await api.verifyMfa(code)
      this.apply(response)
      return response
    },
    async verifyMfaEnrollment(code: string) {
      const response = await api.verifyMfaEnrollment(code)
      this.apply(response)
      return response
    },
    async refresh() {
      const me = await api.me()
      this.apply(me)
    },
    async logout() {
      try {
        await api.logout()
      } finally {
        this.user = null
        this.sessionState = 'ACTIVE'
        this.warnings = {singleOperatorModeEnabled: false}
      }
    },
    clearError() {
      this.error = ''
    }
  }
})
