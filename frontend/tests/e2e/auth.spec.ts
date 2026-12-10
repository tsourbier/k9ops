import { expect, test } from '@playwright/test'

/**
 * These journeys run against a deployed Compose stack with a completed
 * installation. Set K9OPS_E2E_EMAIL and K9OPS_E2E_PASSWORD to run them.
 */
const email = process.env.K9OPS_E2E_EMAIL
const password = process.env.K9OPS_E2E_PASSWORD

test.describe('authentication', () => {
  test.skip(!email || !password, 'E2E credentials are not configured')

  test('signs in, reaches the profile and signs out', async ({page}) => {
    await page.goto('/login')
    await page.getByLabel('Email').fill(email!)
    await page.getByLabel('Password').fill(password!)
    await page.getByRole('button', {name: 'Sign in'}).click()
    await expect(page.getByRole('heading', {name: 'Profile'})).toBeVisible()
    await page.getByRole('button', {name: 'Sign out'}).click()
    await expect(page.getByRole('heading', {name: 'Sign in to K9Ops'})).toBeVisible()
  })

  test('rejects a wrong password without revealing the account', async ({page}) => {
    await page.goto('/login')
    await page.getByLabel('Email').fill(email!)
    await page.getByLabel('Password').fill('definitely-not-the-password')
    await page.getByRole('button', {name: 'Sign in'}).click()
    await expect(page.getByRole('alert')).toContainText('Invalid email or password')
  })
})
