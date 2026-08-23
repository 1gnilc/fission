import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import process from 'node:process';

import tailwindcss from '@tailwindcss/vite';
import { VantResolver } from '@vant/auto-import-resolver';
import vue from '@vitejs/plugin-vue';
import AutoImport from 'unplugin-auto-import/vite';
import Components from 'unplugin-vue-components/vite';
import { defineConfig as defineViteConfig } from 'vite';

import { loadEnv } from './utils/env';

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

function getRuntimeDependencies(root: string) {
  const packageJson = JSON.parse(
    readFileSync(resolve(root, 'package.json'), 'utf8'),
  ) as { dependencies: Record<string, string> };
  return [
    ...Object.entries(packageJson.dependencies)
      .filter(([, version]) => !version.startsWith('workspace:'))
      .map(([name]) => name),
    ...e2eRuntimeDependencies,
  ];
}

function defineConfig() {
  return defineViteConfig(({ mode }) => {
    const root = process.cwd();
    const environment = loadEnv(mode, root);
    const isE2e = process.env.E2E === 'true';

    return {
      base: environment.base,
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
        ? { include: getRuntimeDependencies(root), noDiscovery: true }
        : undefined,
      resolve: {
        alias: {
          '#': resolve(root, 'src'),
        },
      },
      server: {
        port: environment.port,
        proxy: {
          '/api': {
            changeOrigin: true,
            target: `http://localhost:${environment.proxyTargetPort}`,
          },
        },
        strictPort: true,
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
}

export { defineConfig };
