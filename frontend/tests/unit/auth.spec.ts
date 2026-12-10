import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'
import { api, ApiError } from '@/api/client'

vi.mock('@/api/client', async () => {
  const actual = await vi.importActual<typeof import('@/api/client')>('@/api/client')
  return {
    ApiError: actual.ApiError,
    api: {
      csrf: vi.fn(),
      login: vi.fn(),
      me: vi.fn(),
      logout: vi.fn(),
      changePassword: vi.fn(),
      verifyMfa: vi.fn(),
      verifyMfaEnrollment: vi.fn()
    }
  }
})

const user = {
  id: '01900000-0000-7000-8000-000000000001',
  email: 'admin@example.com',
  displayName: 'Admin',
  role: 'ADMIN' as const,
  active: true,
  mfaEnabled: false,
  mustChangePassword: false,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
  version: 0
}

describe('auth store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('applies a successful login response and exposes admin state', async () => {
    vi.mocked(api.login).mockResolvedValue({
      state: 'ACTIVE',
      user,
      securityWarnings: {singleOperatorModeEnabled: false}
    })
    const store = useAuthStore()
    await store.login('admin@example.com', 'correct horse battery')
    expect(store.isAuthenticated).toBe(true)
    expect(store.isAdmin).toBe(true)
    expect(store.sessionState).toBe('ACTIVE')
  })

  it('keeps a generic error and a lockout window on 429', async () => {
    vi.mocked(api.login).mockRejectedValue(
      new ApiError(429, 'AUTH_THROTTLED', 'Too many failed sign-in attempts.')
    )
    const store = useAuthStore()
    await expect(store.login('admin@example.com', 'wrong password')).rejects.toBeInstanceOf(ApiError)
    expect(store.error).toContain('Too many')
    expect(store.lockoutSeconds).toBe(900)
    expect(store.isAuthenticated).toBe(false)
  })

  it('leaves the user unauthenticated when bootstrap receives 401', async () => {
    vi.mocked(api.csrf).mockResolvedValue({token: 'token'})
    vi.mocked(api.me).mockRejectedValue(new ApiError(401, 'AUTH_REQUIRED', 'Authentication required'))
    const store = useAuthStore()
    await store.bootstrap()
    expect(api.me).toHaveBeenCalled()
    expect(store.user).toBeNull()
    expect(store.initialized).toBe(true)
  })
})
