import type {
  AuditEventPage,
  LoginResponse,
  MeResponse,
  MfaEnrollmentStart,
  Settings,
  User,
  UserCreateResponse,
  UserListResponse,
  UserRole
} from './types'

export class ApiError extends Error {
  status: number
  code: string
  correlationId?: string

  constructor(status: number, code: string, message: string, correlationId?: string) {
    super(message)
    this.status = status
    this.code = code
    this.correlationId = correlationId
  }
}

function cookie(name: string): string | null {
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`))
  return match ? decodeURIComponent(match[1]) : null
}

async function refreshCsrf(): Promise<void> {
  await fetch('/api/v1/auth/csrf', {credentials: 'same-origin', headers: {Accept: 'application/json'}})
}

async function request<T>(path: string, init: RequestInit = {}, retried = false): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase()
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  if (init.body) {
    headers.set('Content-Type', 'application/json')
  }
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    const token = cookie('XSRF-TOKEN')
    if (token) {
      headers.set('X-XSRF-TOKEN', token)
    }
  }
  const response = await fetch(path, {
    ...init,
    method,
    headers,
    credentials: 'same-origin'
  })
  if (!response.ok) {
    let code = 'REQUEST_FAILED'
    let detail = response.statusText
    let correlationId: string | undefined
    try {
      const problem = await response.json()
      code = problem.code ?? code
      detail = problem.detail ?? problem.title ?? detail
      correlationId = problem.correlationId
    } catch {
      // Keep the status text when the body is not problem+json.
    }
    if (!retried && response.status === 403 && code === 'CSRF_REJECTED'
        && !['GET', 'HEAD', 'OPTIONS'].includes(method)) {
      // Session-state transitions can rotate the CSRF token; refresh and retry once.
      await refreshCsrf()
      return request<T>(path, init, true)
    }
    throw new ApiError(response.status, code, detail, correlationId)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export const api = {
  csrf: () => request<{ token: string }>('/api/v1/auth/csrf'),
  login: (email: string, password: string) =>
    request<LoginResponse>('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({email, password})
    }),
  me: () => request<MeResponse>('/api/v1/auth/me'),
  logout: () => request<void>('/api/v1/auth/logout', {method: 'POST'}),
  changePassword: (currentPassword: string, newPassword: string, confirmPassword: string) =>
    request<LoginResponse>('/api/v1/auth/password', {
      method: 'POST',
      body: JSON.stringify({currentPassword, newPassword, confirmPassword})
    }),
  verifyMfa: (code: string) =>
    request<LoginResponse>('/api/v1/auth/mfa/verify', {
      method: 'POST',
      body: JSON.stringify({code})
    }),
  startMfaEnrollment: () =>
    request<MfaEnrollmentStart>('/api/v1/auth/mfa/enroll/start', {method: 'POST'}),
  verifyMfaEnrollment: (code: string) =>
    request<LoginResponse>('/api/v1/auth/mfa/enroll/verify', {
      method: 'POST',
      body: JSON.stringify({code})
    }),
  listUsers: (params: Record<string, string | number | boolean | undefined>) => {
    const query = new URLSearchParams()
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== '') {
        query.set(key, String(value))
      }
    })
    return request<UserListResponse>(`/api/v1/admin/users?${query.toString()}`)
  },
  getUser: (id: string) => request<User>(`/api/v1/admin/users/${id}`),
  createUser: (email: string, displayName: string, role: UserRole) =>
    request<UserCreateResponse>('/api/v1/admin/users', {
      method: 'POST',
      body: JSON.stringify({email, displayName, role})
    }),
  updateUser: (id: string, payload: Record<string, unknown>) =>
    request<User>(`/api/v1/admin/users/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload)
    }),
  deactivateUser: (id: string) =>
    request<User>(`/api/v1/admin/users/${id}/deactivate`, {method: 'POST'}),
  reactivateUser: (id: string) =>
    request<User>(`/api/v1/admin/users/${id}/reactivate`, {method: 'POST'}),
  resetUserPassword: (id: string) =>
    request<UserCreateResponse>(`/api/v1/admin/users/${id}/password-reset`, {method: 'POST'}),
  resetUserMfa: (id: string) =>
    request<void>(`/api/v1/admin/users/${id}/mfa-reset`, {method: 'POST'}),
  getSettings: () => request<Settings>('/api/v1/admin/settings'),
  updateSettings: (payload: Record<string, unknown>) =>
    request<Settings>('/api/v1/admin/settings', {
      method: 'PUT',
      body: JSON.stringify(payload)
    }),
  setSingleOperatorMode: (enabled: boolean, confirmation: string, version: number) =>
    request<Settings>('/api/v1/admin/settings/single-operator-mode', {
      method: 'POST',
      body: JSON.stringify({enabled, confirmation, version})
    }),
  listAuditEvents: (params: Record<string, string | number | undefined>) => {
    const query = new URLSearchParams()
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== '') {
        query.set(key, String(value))
      }
    })
    return request<AuditEventPage>(`/api/v1/admin/audit-events?${query.toString()}`)
  }
}
