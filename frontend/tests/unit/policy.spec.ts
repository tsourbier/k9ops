import { describe, expect, it } from 'vitest'
import { navItems, routeForSessionState } from '@/auth/policy'

describe('session and navigation policy', () => {
  it('maps each restricted session state to exactly one route', () => {
    expect(routeForSessionState('PASSWORD_CHANGE_REQUIRED')).toBe('/change-password')
    expect(routeForSessionState('MFA_ENROLLMENT_REQUIRED')).toBe('/mfa/enroll')
    expect(routeForSessionState('MFA_CHALLENGE_REQUIRED')).toBe('/mfa/challenge')
    expect(routeForSessionState('ACTIVE')).toBeNull()
  })

  it('shows admin navigation only to administrators', () => {
    expect(navItems('ADMIN')).toHaveLength(4)
    expect(navItems('OPERATOR')).toEqual([{label: 'Profile', to: '/profile'}])
    expect(navItems('VIEWER')).toEqual([{label: 'Profile', to: '/profile'}])
    expect(navItems(undefined)).toEqual([{label: 'Profile', to: '/profile'}])
  })
})
