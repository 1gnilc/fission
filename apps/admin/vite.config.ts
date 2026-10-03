import process from 'node:process';

import { defineConfig, viteCssLayerPlugin } from '@vben/vite-config';

import ElementPlus from 'unplugin-element-plus/vite';

export default defineConfig(async () => {
  const runtimePort = Number(process.env.VITE_PORT);
  return {
    application: {},
    vite: {
      optimizeDeps: {
        // These lazy UI imports otherwise trigger cold-start reloads during interaction.
        include: [
          'element-plus/es/components/alert/style/css',
          'element-plus/es/components/button/index',
          'element-plus/es/components/message-box/style/css',
          'element-plus/es/components/option/style/css',
          'element-plus/es/components/popover/style/css',
          'element-plus/es/components/select/style/css',
          'element-plus/es/components/tab-pane/style/css',
          'element-plus/es/components/table/style/css',
          'element-plus/es/components/table-column/style/css',
          'element-plus/es/components/tabs/style/css',
        ],
      },
      plugins: [
        // element-plus 的 css 包进 @layer el，使 Tailwind 工具类可覆盖组件样式
        viteCssLayerPlugin({ layerName: 'el', packageName: 'element-plus' }),
        ElementPlus({ format: 'esm' }),
      ],
      server: {
        ...(Number.isInteger(runtimePort) && runtimePort > 0
          ? { port: runtimePort }
          : {}),
        proxy: {
          '/api': {
            changeOrigin: true,
            target: process.env.E2E_API_TARGET,
            ws: true,
          },
        },
        strictPort: true,
      },
    },
  };
});
