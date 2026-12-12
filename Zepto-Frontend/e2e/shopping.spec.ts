import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';
import { mockApi } from './mockApi';

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test('guest browses and searches the catalogue', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Groceries delivered in minutes' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Banana' })).toBeVisible();
  await page.getByLabel('Search products').fill('rice');
  await page.getByRole('button', { name: 'Search' }).click();
  await expect(page.getByText('No products found')).toBeVisible();
  await expect(page).toHaveURL(/q=rice/);
});

test('guest is asked to sign in, then adds to cart', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Add Banana to cart' }).click();
  await expect(page).toHaveURL(/\/login$/);
  await page.getByLabel('Email').fill('asha@example.com');
  await page.getByLabel('Password').fill('wrong');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByText('Invalid email or password')).toBeVisible();
  await page.getByLabel('Password').fill('Secret@123');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/\/$/);
  await page.getByRole('button', { name: 'Add Banana to cart' }).click();
  await expect(page.getByRole('link', { name: 'Cart, 1 items' })).toBeVisible();
  await expect(page.getByRole('group', { name: 'Banana in cart' })).toBeVisible();
  await expect(page.getByText('Added to cart')).toBeHidden({ timeout: 5000 });
  await page.getByRole('link', { name: 'Cart, 1 items' }).click();
  await page.getByRole('button', { name: 'Increase Banana' }).click();
  await expect(page.getByRole('link', { name: 'Cart, 2 items' })).toBeVisible();
});

test('protected pages send guests to sign in', async ({ page }) => {
  await page.goto('/orders');
  await expect(page).toHaveURL(/\/login$/);
});

test('home and login pages have no detectable accessibility violations', async ({ page }) => {
  for (const path of ['/', '/login', '/register']) {
    await page.goto(path);
    await expect(page.locator('main h1').first()).toBeVisible();
    const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa']).analyze();
    expect(results.violations, path).toEqual([]);
  }
});
