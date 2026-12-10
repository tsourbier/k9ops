import { expect, test } from '@playwright/test'

/** Baseline accessibility checks; formal WCAG certification is out of scope. */
test('login page exposes labelled fields and a focusable submit button', async ({page}) => {
  await page.goto('/login')
  await expect(page.getByLabel('Email')).toBeVisible()
  await expect(page.getByLabel('Password')).toBeVisible()
  await expect(page.getByRole('button', {name: 'Sign in'})).toBeVisible()
  await page.keyboard.press('Tab')
  await expect(page.locator(':focus')).toBeVisible()
})
