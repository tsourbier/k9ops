import type { SessionState, UserRole } from '@/api/types'

/** The only route a restricted session may reach. */
export function routeForSessionState(state: SessionState): string | null {
  switch (state) {
    case 'PASSWORD_CHANGE_REQUIRED':
      return '/change-password'
    case 'MFA_ENROLLMENT_REQUIRED':
      return '/mfa/enroll'
    case 'MFA_CHALLENGE_REQUIRED':
      return '/mfa/challenge'
    default:
      return null
  }
}

export function canAccessAdmin(role: UserRole | undefined): boolean {
  return role === 'ADMIN'
}

export function canManageUsers(role: UserRole | undefined): boolean {
  return role === 'ADMIN'
}

export function navItems(role: UserRole | undefined): Array<{label: string; to: string}> {
  const items = [
    {label: 'Profile', to: '/profile'},
    {label: 'Users', to: '/admin/users'},
    {label: 'Policy', to: '/admin/settings'},
    {label: 'Audit', to: '/admin/audit'}
  ]
  return canAccessAdmin(role) ? items : items.slice(0, 1)
}
