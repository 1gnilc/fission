import { Buffer } from 'node:buffer';
import { createHash } from 'node:crypto';
import { constants } from 'node:fs';
import {
  access,
  mkdir,
  mkdtemp,
  readFile,
  rm,
  writeFile,
} from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';

import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  ensureCloudflared,
  resolveReleaseAsset,
  runTunnel,
} from './tunnel.mjs';

const temporaryDirectories = [];

function createTarGzip(name, content) {
  const header = Buffer.alloc(512);
  header.write(name, 0, 100, 'utf8');
  header.write(`${content.length.toString(8).padStart(11, '0')}\0`, 124, 12);
  header[156] = '0'.codePointAt(0);
  const padding = Buffer.alloc((512 - (content.length % 512)) % 512);
  return gzipSync(
    Buffer.concat([header, content, padding, Buffer.alloc(1024)]),
  );
}

afterEach(async () => {
  await Promise.all(
    temporaryDirectories
      .splice(0)
      .map((directory) => rm(directory, { force: true, recursive: true })),
  );
});

describe('cloudflare tunnel launcher', () => {
  it('starts a Quick Tunnel for the externally supplied port', async () => {
    const ensureCloudflared = vi.fn().mockResolvedValue('/cache/cloudflared');
    const spawnCommand = vi.fn(() => ({ status: 0 }));

    await expect(
      runTunnel(['3888'], { ensureCloudflared, spawnCommand }),
    ).resolves.toBe(0);

    expect(ensureCloudflared).toHaveBeenCalledOnce();
    expect(spawnCommand).toHaveBeenCalledWith(
      '/cache/cloudflared',
      ['tunnel', '--url', 'http://localhost:3888'],
      { stdio: 'inherit' },
    );
  });

  it.each([
    [[], 'Usage: pnpm tunnel <port>'],
    [['0'], 'Invalid port in command line: 0'],
    [['65536'], 'Invalid port in command line: 65536'],
    [['3888.5'], 'Invalid port in command line: 3888.5'],
    [['not-a-port'], 'Invalid port in command line: not-a-port'],
    [['3888', 'extra'], 'Usage: pnpm tunnel <port>'],
  ])('rejects invalid CLI arguments: %j', async (args, message) => {
    const ensureCloudflared = vi.fn();

    await expect(runTunnel(args, { ensureCloudflared })).rejects.toThrow(
      message,
    );
    expect(ensureCloudflared).not.toHaveBeenCalled();
  });

  it.each([
    ['darwin', 'x64', 'cloudflared-darwin-amd64.tgz', true],
    ['darwin', 'arm64', 'cloudflared-darwin-arm64.tgz', true],
    ['linux', 'x64', 'cloudflared-linux-amd64', false],
    ['linux', 'arm64', 'cloudflared-linux-arm64', false],
    ['win32', 'x64', 'cloudflared-windows-amd64.exe', false],
    ['win32', 'arm64', 'cloudflared-windows-amd64.exe', false],
    ['win32', 'ia32', 'cloudflared-windows-386.exe', false],
  ])(
    'selects the official release asset for %s %s',
    (platform, arch, name, archive) => {
      expect(resolveReleaseAsset(platform, arch)).toEqual({ archive, name });
    },
  );

  it('downloads and verifies cloudflared when it is not installed', async () => {
    const root = await mkdtemp(join(tmpdir(), 'fission-cloudflared-test-'));
    temporaryDirectories.push(root);
    const cacheDirectory = join(root, 'cache');
    const binary = Buffer.from('downloaded cloudflared');
    const digest = createHash('sha256').update(binary).digest('hex');
    const downloadUrl = 'https://downloads.example/cloudflared-linux-amd64';
    const fetchImpl = vi
      .fn()
      .mockResolvedValueOnce(
        Response.json({
          assets: [
            {
              browser_download_url: downloadUrl,
              digest: `sha256:${digest}`,
              name: 'cloudflared-linux-amd64',
            },
          ],
        }),
      )
      .mockResolvedValueOnce(new Response(binary, { status: 200 }));

    const executable = await ensureCloudflared({
      arch: 'x64',
      cacheDirectory,
      env: { PATH: '' },
      fetchImpl,
      platform: 'linux',
      stdout: { write: vi.fn() },
    });

    expect(executable).toBe(join(cacheDirectory, 'cloudflared'));
    await expect(readFile(executable)).resolves.toEqual(binary);
    await expect(access(executable, constants.X_OK)).resolves.toBeUndefined();
    expect(fetchImpl).toHaveBeenNthCalledWith(2, downloadUrl);
  });

  it('reuses cloudflared from PATH without downloading it again', async () => {
    const root = await mkdtemp(join(tmpdir(), 'fission-cloudflared-test-'));
    temporaryDirectories.push(root);
    const systemDirectory = join(root, 'bin');
    const systemExecutable = join(systemDirectory, 'cloudflared');
    await mkdir(systemDirectory);
    await writeFile(systemExecutable, 'installed cloudflared', { mode: 0o755 });
    const fetchImpl = vi.fn();

    await expect(
      ensureCloudflared({
        arch: 'x64',
        cacheDirectory: join(root, 'cache'),
        env: { PATH: systemDirectory },
        fetchImpl,
        platform: 'linux',
        stdout: { write: vi.fn() },
      }),
    ).resolves.toBe(systemExecutable);
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  it('reuses the previously downloaded executable from the cache', async () => {
    const root = await mkdtemp(join(tmpdir(), 'fission-cloudflared-test-'));
    temporaryDirectories.push(root);
    const cacheDirectory = join(root, 'cache');
    const cachedExecutable = join(cacheDirectory, 'cloudflared');
    await mkdir(cacheDirectory);
    await writeFile(cachedExecutable, 'cached cloudflared', { mode: 0o755 });
    const fetchImpl = vi.fn();

    await expect(
      ensureCloudflared({
        arch: 'x64',
        cacheDirectory,
        env: { PATH: '' },
        fetchImpl,
        platform: 'linux',
        stdout: { write: vi.fn() },
      }),
    ).resolves.toBe(cachedExecutable);
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  it('extracts the cloudflared executable from the macOS archive', async () => {
    const root = await mkdtemp(join(tmpdir(), 'fission-cloudflared-test-'));
    temporaryDirectories.push(root);
    const cacheDirectory = join(root, 'cache');
    const binary = Buffer.from('macOS cloudflared');
    const archive = createTarGzip('cloudflared', binary);
    const digest = createHash('sha256').update(archive).digest('hex');
    const fetchImpl = vi
      .fn()
      .mockResolvedValueOnce(
        Response.json({
          assets: [
            {
              browser_download_url: 'https://downloads.example/darwin.tgz',
              digest: `sha256:${digest}`,
              name: 'cloudflared-darwin-arm64.tgz',
            },
          ],
        }),
      )
      .mockResolvedValueOnce(new Response(archive, { status: 200 }));

    const executable = await ensureCloudflared({
      arch: 'arm64',
      cacheDirectory,
      env: { PATH: '' },
      fetchImpl,
      platform: 'darwin',
      stdout: { write: vi.fn() },
    });

    await expect(readFile(executable)).resolves.toEqual(binary);
    await expect(access(executable, constants.X_OK)).resolves.toBeUndefined();
  });
});
