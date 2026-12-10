import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import AppShell from '@/components/AppShell.vue'
import { useAuthStore } from '@/stores/auth'

describe('AppShell single-operator warning', () => {
  it('shows the persistent warning to a non-admin when the mode is enabled', async () => {
    setActivePinia(createPinia())
    const auth = useAuthStore()
    auth.user = {
      id: '1',
      email: 'viewer@example.com',
      displayName: 'Viewer',
      role: 'VIEWER',
      active: true,
      mfaEnabled: false,
      mustChangePassword: false,
      createdAt: '2026-01-01T00:00:00Z',
      updatedAt: '2026-01-01T00:00:00Z',
      version: 0
    }
    auth.warnings = {singleOperatorModeEnabled: true}
    const wrapper = mount(AppShell, {
      global: {stubs: {RouterLink: true}},
      slots: {default: '<p>content</p>'}
    })
    expect(wrapper.text()).toContain('Single-operator mode is enabled')
    // A non-admin sees only the warning, not the admin navigation.
    expect(wrapper.text()).not.toContain('Audit')
    expect(wrapper.text()).not.toContain('Policy')
  })
})
