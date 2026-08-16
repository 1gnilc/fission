import { readFileSync } from 'node:fs';
import process from 'node:process';
import { fileURLToPath, URL } from 'node:url';

import tailwindcss from '@tailwindcss/vite';
import { VantResolver } from '@vant/auto-import-resolver';
import vue from '@vitejs/plugin-vue';
import AutoImport from 'unplugin-auto-import/vite';
import Components from 'unplugin-vue-components/vite';
import { defineConfig, loadEnv } from 'vite';

const packageJson = JSON.parse(
  readFileSync(new URL('package.json', import.meta.url), 'utf8'),
) as { dependencies: Record<string, string> };
const e2eRuntimeDependencies = [
  '@vben-core/shared/cache',
  '@vben-core/shared/color',
  '@vben-core/shared/constants',
  '@vben-core/shared/utils',
  '@vben/request',
  '@vben/utils',
  'dayjs/locale/en',
  'dayjs/locale/yo',
  'dayjs/locale/zh-cn',
  'dayjs/plugin/timezone.js',
  'dayjs/plugin/utc.js',
  'vant/es',
];
const runtimeDependencies = [
  ...Object.entries(packageJson.dependencies)
    .filter(([, version]) => !version.startsWith('workspace:'))
    .map(([name]) => name),
  ...e2eRuntimeDependencies,
];

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const isE2e = process.env.E2E === 'true';

  return {
    base: env.VITE_APP_BASE || '/',
    plugins: [
      tailwindcss(),
      vue(),
      AutoImport({
        dts: isE2e ? false : 'auto-imports.d.ts',
        resolvers: [VantResolver()],
      }),
      Components({
        dts: isE2e ? false : 'components.d.ts',
        resolvers: [VantResolver()],
      }),
    ],
    optimizeDeps: isE2e
      ? { include: runtimeDependencies, noDiscovery: true }
      : undefined,
    resolve: {
      alias: {
        '#': fileURLToPath(new URL('src', import.meta.url)),
      },
    },
    server: {
      port: Number(env.VITE_APP_PORT || 5078),
      proxy: {
        '/api': {
          changeOrigin: true,
          target: 'http://localhost:3888',
        },
      },
    },
    test: {
      environment: 'happy-dom',
      server: {
        deps: {
          inline: ['vant'],
        },
      },
      setupFiles: ['./src/test/setup.ts'],
    },
  };
});
