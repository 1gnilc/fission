// cspell:ignore Dfailsafe Dsurefire
import { readFileSync } from 'node:fs';

import { defineConfig, devices } from 'playwright/test';

function readEnvPort(path: string, name: string) {
  const value = readFileSync(path, 'utf8')
    .split(/\r?\n/u)
    .find((line) => line.startsWith(`${name}=`))
    ?.slice(name.length + 1);
  if (!value || !/^\d+$/u.test(value)) {
    throw new Error(`${name} must be configured in ${path}.`);
  }
  return value;
}

function readBackendPort() {
  const application = readFileSync(
    'apps/server/fission-bootstrap/src/main/resources/application.yml',
    'utf8',
  );
  const value = /^server:\s*\n\s+port:\s*(\d+)\s*$/mu.exec(application)?.[1];
  if (!value) throw new Error('server.port must be configured.');
  return value;
}

const backendPort = readBackendPort();
const adminPort = readEnvPort('apps/admin/.env.development', 'VITE_PORT');
const mobilePort = readEnvPort('apps/mobile/.env.development', 'VITE_APP_PORT');
const backendUrl = `http://127.0.0.1:${backendPort}`;
const adminUrl = `http://127.0.0.1:${adminPort}`;
const mobileUrl = `http://127.0.0.1:${mobilePort}`;

export default defineConfig({
  expect: { timeout: 10_000 },
  forbidOnly: !!process.env.CI,
  fullyParallel: false,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  retries: process.env.CI ? 1 : 0,
  testDir: './tests/e2e',
  timeout: 45_000,
  projects: [
    {
      name: 'admin',
      testMatch: 'admin-smoke.spec.ts',
      use: { ...devices['Desktop Chrome'], baseURL: adminUrl },
    },
    {
      name: 'mobile',
      testMatch: 'mobile-smoke.spec.ts',
      use: { ...devices['Pixel 5'], baseURL: mobileUrl },
    },
  ],
  use: {
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    video: 'retain-on-failure',
  },
  webServer: [
    {
      command:
        'pnpm exec cross-env RUN_E2E_SERVER=true mvn --batch-mode --no-transfer-progress -f apps/server/pom.xml -pl :fission-bootstrap -am -Dit.test=E2eServerIT -Dsurefire.failIfNoSpecifiedTests=false -Dfailsafe.failIfNoSpecifiedTests=false verify',
      reuseExistingServer: false,
      timeout: 180_000,
      url: `${backendUrl}/api/sys/admin/user-info`,
    },
    {
      command: `pnpm exec cross-env E2E_API_TARGET=${backendUrl} pnpm --filter=@app/admin run dev --host 127.0.0.1`,
      reuseExistingServer: false,
      timeout: 120_000,
      url: adminUrl,
    },
    {
      command:
        'pnpm exec cross-env E2E=true pnpm --filter=@app/mobile run dev --host 127.0.0.1',
      reuseExistingServer: false,
      timeout: 120_000,
      url: mobileUrl,
    },
  ],
  workers: 1,
});
