import type { Environment, EnvironmentVariables } from '../typing';

import { loadEnv as loadViteEnv } from 'vite';

const getNumber = (value: string | undefined, fallback: number) =>
  Number(value) || fallback;

function loadEnv(mode: string, root: string): Environment {
  const environment = loadViteEnv(mode, root, [
    'VITE_APP_',
    'VITE_ROUTER_HISTORY',
  ]) as EnvironmentVariables;

  return {
    base: environment.VITE_APP_BASE ?? '/',
    port: getNumber(environment.VITE_APP_PORT, 5078),
    proxyTargetPort: getNumber(environment.VITE_APP_PROXY_TARGET_PORT, 3888),
  };
}

export { loadEnv };
