import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import UsersView from '@/views/UsersView.vue'
import { api } from '@/api/client'

vi.mock('@/api/client', () => ({
  api: {
    listUsers: vi.fn(),
    deactivateUser: vi.fn(),
    reactivateUser: vi.fn(),
    resetUserPassword: vi.fn(),
    resetUserMfa: vi.fn()
  }
}))

vi.mocked(api.listUsers).mockResolvedValue({
  items: [
    {
      id: '1',
      email: 'operator@example.com',
      displayName: 'Operator',
      role: 'OPERATOR',
      active: true,
      mfaEnabled: true,
      mustChangePassword: false,
      createdAt: '2026-01-01T00:00:00Z',
      updatedAt: '2026-01-01T00:00:00Z',
      version: 0
    }
  ],
  page: 0,
  size: 20,
  total: 1
})

describe('UsersView', () => {
  it('lists users and their role and status', async () => {
    setActivePinia(createPinia())
    const wrapper = mount(UsersView, {global: {stubs: {RouterLink: true}}})
    await flushPromises()
    expect(wrapper.text()).toContain('operator@example.com')
    expect(wrapper.text()).toContain('OPERATOR')
    expect(wrapper.text()).toContain('Active')
  })
})
