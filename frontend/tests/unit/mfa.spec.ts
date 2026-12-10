import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import MfaEnrollmentView from '@/views/MfaEnrollmentView.vue'
import { api } from '@/api/client'

vi.mock('@/api/client', () => ({
  api: {
    startMfaEnrollment: vi.fn(),
    verifyMfaEnrollment: vi.fn()
  }
}))

vi.mocked(api.startMfaEnrollment).mockResolvedValue({
  secret: 'JBSWY3DPEHPK3PXP',
  otpauthUri: 'otpauth://totp/K9Ops:admin@example.com?secret=JBSWY3DPEHPK3PXP',
  expiresAt: '2026-01-02T00:00:00Z'
})

describe('MfaEnrollmentView', () => {
  it('shows the one-time secret and otpauth URI once enrollment starts', async () => {
    setActivePinia(createPinia())
    const wrapper = mount(MfaEnrollmentView)
    await flushPromises()
    expect(wrapper.text()).toContain('JBSWY3DPEHPK3PXP')
    expect(wrapper.text()).toContain('otpauth://totp/')
  })
})
