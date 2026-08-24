import { Buffer } from 'node:buffer';
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { constants } from 'node:fs';
import {
  access,
  chmod,
  mkdir,
  mkdtemp,
  rename,
  rm,
  writeFile,
} from 'node:fs/promises';
import { homedir } from 'node:os';
import { basename, delimiter, join, resolve } from 'node:path';
import process from 'node:process';
import { fileURLToPath } from 'node:url';
import { gunzipSync } from 'node:zlib';

import { parsePort } from '../../../scripts/port.mjs';

const latestReleaseUrl =
  'https://api.github.com/repos/cloudflare/cloudflared/releases/latest';

const platformDefinitions = {
  darwin: {
    assets: {
      arm64: 'cloudflared-darwin-arm64.tgz',
      x64: 'cloudflared-darwin-amd64.tgz',
    },
    cacheDirectory: (_env, userDirectory) =>
      join(userDirectory, 'Library', 'Caches', 'fission', 'cloudflared'),
    executableMode: constants.X_OK,
    executableName: 'cloudflared',
    requiresChmod: true,
  },
  linux: {
    assets: {
      arm: 'cloudflared-linux-arm',
      arm64: 'cloudflared-linux-arm64',
      ia32: 'cloudflared-linux-386',
      x64: 'cloudflared-linux-amd64',
    },
    cacheDirectory: (env, userDirectory) =>
      join(
        env.XDG_CACHE_HOME || join(userDirectory, '.cache'),
        'fission',
        'cloudflared',
      ),
    executableMode: constants.X_OK,
    executableName: 'cloudflared',
    requiresChmod: true,
  },
  win32: {
    assets: {
      arm64: 'cloudflared-windows-amd64.exe',
      ia32: 'cloudflared-windows-386.exe',
      x64: 'cloudflared-windows-amd64.exe',
    },
    cacheDirectory: (env, userDirectory) =>
      join(
        env.LOCALAPPDATA || join(userDirectory, 'AppData', 'Local'),
        'fission',
        'cloudflared',
      ),
    executableMode: constants.F_OK,
    executableName: 'cloudflared.exe',
    requiresChmod: false,
  },
};

function resolvePlatformDefinition(platform) {
  const definition = platformDefinitions[platform];
  if (!definition) throw new Error(`Unsupported platform: ${platform}`);
  return definition;
}

function resolveReleaseAsset(platform, arch) {
  const name = resolvePlatformDefinition(platform).assets[arch];

  if (!name) {
    throw new Error(`Unsupported platform: ${platform} ${arch}`);
  }
  return { archive: name.endsWith('.tgz'), name };
}

async function fetchResponse(url, fetchImpl, options) {
  const response =
    options === undefined
      ? await fetchImpl(url)
      : await fetchImpl(url, options);
  if (!response.ok) {
    throw new Error(`Download request failed (${response.status}): ${url}`);
  }
  return response;
}

async function isExecutable(file, mode) {
  try {
    await access(file, mode);
    return true;
  } catch (error) {
    if (error.code === 'ENOENT' || error.code === 'EACCES') return false;
    throw error;
  }
}

async function findCloudflaredOnPath(platformDefinition, env) {
  const pathValue = env.PATH ?? env.Path ?? env.path;
  if (!pathValue) return null;

  for (const pathEntry of pathValue.split(delimiter)) {
    const directory = pathEntry.replaceAll(/^"|"$/gu, '');
    if (!directory) continue;
    const candidate = join(directory, platformDefinition.executableName);
    if (await isExecutable(candidate, platformDefinition.executableMode)) {
      return candidate;
    }
  }
  return null;
}

function extractCloudflaredArchive(archive) {
  const tar = gunzipSync(archive);

  for (let offset = 0; offset + 512 <= tar.length;) {
    const header = tar.subarray(offset, offset + 512);
    if (header.every((byte) => byte === 0)) break;

    const nameEnd = header.indexOf(0, 0);
    const name = header
      .subarray(0, nameEnd === -1 || nameEnd > 100 ? 100 : nameEnd)
      .toString('utf8');
    const sizeField = header.subarray(124, 136);
    const sizeEnd = sizeField.indexOf(0);
    const rawSize = sizeField
      .subarray(0, sizeEnd === -1 ? sizeField.length : sizeEnd)
      .toString('ascii')
      .trim();
    if (!/^[0-7]+$/u.test(rawSize)) {
      throw new Error(`Invalid tar entry size for ${name || 'unnamed entry'}`);
    }

    const size = Number.parseInt(rawSize, 8);
    const contentStart = offset + 512;
    const contentEnd = contentStart + size;
    if (contentEnd > tar.length) {
      throw new Error(`Truncated tar entry: ${name || 'unnamed entry'}`);
    }

    const type = header[156];
    if (
      basename(name) === 'cloudflared' &&
      (type === 0 || type === '0'.codePointAt(0))
    ) {
      return Buffer.from(tar.subarray(contentStart, contentEnd));
    }

    offset = contentStart + Math.ceil(size / 512) * 512;
  }

  throw new Error('cloudflared executable not found in release archive');
}

async function ensureCloudflared({
  arch = process.arch,
  cacheDirectory,
  env = process.env,
  fetchImpl = globalThis.fetch,
  platform = process.platform,
  stdout = process.stdout,
} = {}) {
  const platformDefinition = resolvePlatformDefinition(platform);
  const systemExecutable = await findCloudflaredOnPath(platformDefinition, env);
  if (systemExecutable) {
    stdout.write(`Using cloudflared at ${systemExecutable}\n`);
    return systemExecutable;
  }

  const installDirectory =
    cacheDirectory ?? platformDefinition.cacheDirectory(env, homedir());
  const executable = join(installDirectory, platformDefinition.executableName);
  if (await isExecutable(executable, platformDefinition.executableMode)) {
    stdout.write(`Using cloudflared at ${executable}\n`);
    return executable;
  }

  const releaseAsset = resolveReleaseAsset(platform, arch);
  stdout.write(`Installing cloudflared for ${platform} ${arch}...\n`);
  const releaseResponse = await fetchResponse(latestReleaseUrl, fetchImpl, {
    headers: {
      Accept: 'application/vnd.github+json',
      'User-Agent': 'fission-cloudflare-tunnel',
    },
  });
  const release = await releaseResponse.json();
  const asset = release.assets?.find(
    (candidate) => candidate.name === releaseAsset.name,
  );
  if (!asset?.browser_download_url) {
    throw new Error(`Release asset not found: ${releaseAsset.name}`);
  }

  const expectedDigest = asset.digest?.match(/^sha256:([a-f\d]{64})$/u)?.[1];
  if (!expectedDigest) {
    throw new Error(
      `Release asset has no SHA-256 digest: ${releaseAsset.name}`,
    );
  }

  const downloadResponse = await fetchResponse(
    asset.browser_download_url,
    fetchImpl,
  );
  const download = Buffer.from(await downloadResponse.arrayBuffer());
  const actualDigest = createHash('sha256').update(download).digest('hex');
  if (actualDigest !== expectedDigest) {
    throw new Error(`SHA-256 mismatch for ${releaseAsset.name}`);
  }

  await mkdir(installDirectory, { recursive: true });
  const temporaryDirectory = await mkdtemp(
    join(installDirectory, '.cloudflared-'),
  );
  try {
    const temporaryExecutable = join(temporaryDirectory, basename(executable));
    const executableContents = releaseAsset.archive
      ? extractCloudflaredArchive(download)
      : download;
    await writeFile(temporaryExecutable, executableContents, { mode: 0o755 });
    await rename(temporaryExecutable, executable);
    if (platformDefinition.requiresChmod) await chmod(executable, 0o755);
  } finally {
    await rm(temporaryDirectory, { force: true, recursive: true });
  }

  await access(executable, platformDefinition.executableMode);
  stdout.write(`cloudflared installed at ${executable}\n`);
  return executable;
}

async function runTunnel(
  args,
  {
    ensureCloudflared: ensureCloudflaredDependency = ensureCloudflared,
    spawnCommand = spawnSync,
  } = {},
) {
  if (args.length !== 1) {
    throw new Error('Usage: pnpm tunnel <port>');
  }

  const port = parsePort(args[0], 'command line');
  const executable = await ensureCloudflaredDependency();
  const result = spawnCommand(
    executable,
    ['tunnel', '--url', `http://localhost:${port}`],
    { stdio: 'inherit' },
  );

  if (result.error) throw result.error;
  return result.status ?? 1;
}

async function main() {
  try {
    return await runTunnel(process.argv.slice(2));
  } catch (error) {
    process.stderr.write(`${error.message}\n`);
    return 1;
  }
}

const isMain =
  process.argv[1] &&
  resolve(process.argv[1]) === resolve(fileURLToPath(import.meta.url));

if (isMain) process.exitCode = await main();

export { ensureCloudflared, resolveReleaseAsset, runTunnel };
