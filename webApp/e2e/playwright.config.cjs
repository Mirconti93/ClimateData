const { defineConfig } = require('@playwright/test');

if (!process.env.CLIMATE_WEB_URL || !process.env.CLIMATE_E2E_RESULT || !process.env.CLIMATE_E2E_OUTPUT) {
  throw new Error('Run via tools/verify.py integration-smoke-android-web with external outputs');
}
module.exports = defineConfig({
  testDir: '.',
  testMatch: 'integration-smoke.spec.cjs',
  timeout: 30000,
  retries: 0,
  workers: 1,
  reporter: [['json', { outputFile: process.env.CLIMATE_E2E_RESULT }]],
  outputDir: process.env.CLIMATE_E2E_OUTPUT,
  use: { baseURL: process.env.CLIMATE_WEB_URL, headless: true },
  projects: ['chromium', 'firefox', 'webkit'].map(browserName => ({ name: browserName, use: { browserName } })),
});
