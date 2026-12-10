import { describe, expect, it } from 'vitest'
import { canAccessAdmin, canManageUsers, navItems } from '@/auth/policy'

describe('role-aware navigation', () => {
  it('grants admin surfaces to ADMIN only', () => {
    expect(canAccessAdmin('ADMIN')).toBe(true)
    expect(canManageUsers('ADMIN')).toBe(true)
    expect(canAccessAdmin('OPERATOR')).toBe(false)
    expect(canAccessAdmin('VIEWER')).toBe(false)
  })

  it('hides admin routes from non-admins', () => {
    expect(navItems('VIEWER').map((item) => item.to)).toEqual(['/profile'])
    expect(navItems('OPERATOR').map((item) => item.to)).toEqual(['/profile'])
    expect(navItems('ADMIN').map((item) => item.to)).toContain('/admin/users')
    expect(navItems('ADMIN').map((item) => item.to)).toContain('/admin/settings')
    expect(navItems('ADMIN').map((item) => item.to)).toContain('/admin/audit')
  })
})
