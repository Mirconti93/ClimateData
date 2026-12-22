const { test, expect } = require('@playwright/test');

// Independent sentinel; never import expected values from the application or inject fake DOM.
const description = 'Confronta il meteo giornaliero con gli anni precedenti. ' +
  'La ricerca delle località e i dati Open-Meteo non sono ancora disponibili.';

test('production entry point renders the shared use case sentinel and survives reload', async ({ page }) => {
  const errors = [];
  const bundles = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('response', response => {
    if (new URL(response.url()).pathname.endsWith('/webApp.js')) bundles.push(response.status());
  });
  const response = await page.goto('/', { waitUntil: 'networkidle' });
  expect(response.status()).toBe(200);
  await expect(page.getByRole('heading', { name: 'ClimateData', exact: true })).toBeVisible();
  await expect(page.locator('main p')).toHaveText(description);
  await page.reload({ waitUntil: 'networkidle' });
  await expect(page.getByRole('heading', { name: 'ClimateData', exact: true })).toBeVisible();
  await expect(page.locator('main p')).toHaveText(description);
  expect(bundles.length).toBeGreaterThanOrEqual(1);
  expect(bundles.every(status => status === 200 || status === 304)).toBeTruthy();
  expect(errors).toEqual([]);
});
