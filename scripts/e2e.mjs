import { spawnSync } from 'node:child_process';
import { dirname, resolve } from 'node:path';
import process from 'node:process';
import { fileURLToPath } from 'node:url';

import { loadStartingPorts, reserveDevelopmentPorts } from './dev.mjs';

const repositoryRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');

function createE2eEnvironment(ports, baseEnvironment = process.env) {
  return {
    ...baseEnvironment,
    E2E_ADMIN_PORT: String(ports.admin),
    E2E_MOBILE_PORT: String(ports.mobile),
    E2E_SERVER_PORT: String(ports.server),
  };
}

function normalizePlaywrightArgs(args) {
  return args[0] === '--' ? args.slice(1) : args;
}

async function releaseReservations(reservations) {
  const results = await Promise.allSettled(
    Object.values(reservations).map((reservation) => reservation.release()),
  );
  const errors = results
    .filter((result) => result.status === 'rejected')
    .map((result) => result.reason);
  if (errors.length > 0) {
    throw new AggregateError(errors, 'Could not release reserved E2E ports');
  }
}

async function runE2e({
  args = process.argv.slice(2),
  baseEnvironment = process.env,
  commandRunner = spawnSync,
  loadPorts = loadStartingPorts,
  platform = process.platform,
  reservePorts = reserveDevelopmentPorts,
  root = repositoryRoot,
} = {}) {
  const startingPorts = await loadPorts(root);
  const selection = await reservePorts(startingPorts);
  await releaseReservations(selection.reservations);

  const command = platform === 'win32' ? 'pnpm.cmd' : 'pnpm';
  const result = commandRunner(
    command,
    ['exec', 'playwright', 'test', ...normalizePlaywrightArgs(args)],
    {
      cwd: root,
      env: createE2eEnvironment(selection.ports, baseEnvironment),
      shell: platform === 'win32',
      stdio: 'inherit',
    },
  );
  if (result.error) throw result.error;
  return result.status ?? 1;
}

export { createE2eEnvironment, runE2e };

if (
  process.argv[1] &&
  resolve(process.argv[1]) === fileURLToPath(import.meta.url)
) {
  runE2e()
    .then((exitCode) => {
      process.exitCode = exitCode;
    })
    .catch((error) => {
      console.error(error.message);
      process.exitCode = 1;
    });
}
