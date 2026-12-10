import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import AuditView from '@/views/AuditView.vue'
import { api } from '@/api/client'

vi.mock('@/api/client', () => ({
  api: {listAuditEvents: vi.fn()}
}))

vi.mocked(api.listAuditEvents).mockResolvedValue({
  items: [
    {
      id: '1',
      occurredAt: '2026-01-01T00:00:00Z',
      correlationId: 'corr-1',
      actorType: 'USER',
      actorUserId: '1',
      action: 'AUTH_LOGIN',
      severity: 'INFO',
      targetType: 'SESSION',
      targetId: 's1',
      outcome: 'SUCCESS',
      singleOperatorOverride: false,
      details: {password: '[REDACTED]', note: 'ok'}
    }
  ],
  page: 0,
  size: 25,
  total: 1
})

describe('AuditView', () => {
  it('renders redacted audit details', async () => {
    setActivePinia(createPinia())
    const wrapper = mount(AuditView)
    await flushPromises()
    expect(wrapper.text()).toContain('AUTH_LOGIN')
    expect(wrapper.text()).toContain('[REDACTED]')
  })
})
