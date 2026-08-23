import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

import { afterEach, describe, expect, it, vi } from 'vitest';

import { loadEnv } from './index';

const temporaryDirectories: string[] = [];

async function createEnvironment(files: Record<string, string>) {
  const directory = await mkdtemp(join(tmpdir(), 'fission-vite-config-'));
  temporaryDirectories.push(directory);
  await Promise.all(
    Object.entries(files).map(([name, content]) =>
      writeFile(join(directory, name), content, 'utf8'),
    ),
  );
  return directory;
}

afterEach(async () => {
  vi.unstubAllEnvs();
  await Promise.all(
    temporaryDirectories
      .splice(0)
      .map((directory) => rm(directory, { force: true, recursive: true })),
  );
});

describe('vite environment', () => {
  it('loads mode files and lets a process override select the proxy port', async () => {
    const root = await createEnvironment({
      '.env': 'VITE_APP_BASE=/app/\n',
      '.env.development':
        'VITE_APP_PORT=6088\nVITE_APP_PROXY_TARGET_PORT=3888\n',
    });
    vi.stubEnv('VITE_APP_PROXY_TARGET_PORT', '3999');

    expect(loadEnv('development', root)).toEqual({
      base: '/app/',
      port: 6088,
      proxyTargetPort: 3999,
    });
  });

  it('uses defaults when optional port values are absent', async () => {
    const root = await createEnvironment({ '.env': 'VITE_APP_BASE=/\n' });

    expect(loadEnv('production', root)).toEqual({
      base: '/',
      port: 5078,
      proxyTargetPort: 3888,
    });
  });
});
