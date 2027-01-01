import { describe, expect, it } from 'vitest'
import { totp } from '../e2e/totp'

// RFC 6238 appendix B, SHA-1 seed "12345678901234567890".
const secret = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ'

describe('totp', () => {
  it.each([
    [59, '94287082'],
    [1111111109, '07081804'],
    [1111111111, '14050471'],
    [1234567890, '89005924'],
    [2000000000, '69279037'],
    [20000000000, '65353130']
  ])('matches the RFC 6238 vector at %s', (seconds, expected) => {
    expect(totp(secret, seconds * 1000, 30, 8)).toBe(expected)
  })

  it('returns six digits by default', () => {
    expect(totp(secret, 59_000)).toHaveLength(6)
  })
})
