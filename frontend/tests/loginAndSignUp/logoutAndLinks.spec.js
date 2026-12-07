import { test, expect } from '@playwright/test';
import { runLogIn_OnlyTest } from './loginFlow.js';
import { BASE_URL } from '../../playwright.config.js';

const backendUrl = 'http://localhost:8080';

const customer = {
  role: 'Existing Customer',
  name: 'Sam Patel',
  email: 'sam.patel@example.com',
  password: 'P@ssw0rd!',
  userType: 'Customer',
  submit: false,
};

test('log out ends the session on the server', async ({ page }, testInfo) => {
  await runLogIn_OnlyTest(page, testInfo, customer);

  const token = await page.evaluate(() => localStorage.getItem('api_token'));
  expect(token).toBeTruthy();

  // the token works while signed in
  const before = await page.request.get(`${backendUrl}/api/users/me`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  expect(before.status()).toBe(200);

  const logoutResponse = page.waitForResponse((response) =>
    response.url().includes('/api/users/logout'),
  );
  await page.getByRole('button', { name: 'Log out' }).click();
  expect((await logoutResponse).status()).toBe(204);
  await page.waitForURL('**/login');
  expect(await page.evaluate(() => localStorage.getItem('api_token'))).toBeNull();

  // the same token must not work after signing out
  const after = await page.request.get(`${backendUrl}/api/users/me`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  expect(after.status()).toBe(401);
});

test('login and sign up pages link to each other', async ({ page }) => {
  await page.goto(BASE_URL + 'login');
  await page.getByRole('link', { name: 'Create an account' }).click();
  await expect(page).toHaveURL(/\/sign-up$/);
  await expect(page.getByRole('heading', { name: 'Sign Up' })).toBeVisible();

  await page.getByRole('link', { name: 'Log in' }).click();
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('heading', { name: 'Login' })).toBeVisible();
});
