// @vitest-environment node
import { createServer as createHttpServer } from 'node:http';
import { resolve } from 'node:path';

import tailwindcss from '@tailwindcss/vite';
import { createServer } from 'vite';
import { describe, expect, it, vi } from 'vitest';

const root = resolve(import.meta.dirname, '../../../..');

describe('application Tailwind source boundaries', () => {
  it.each([
    {
      app: 'admin',
      css: 'packages/@core/base/design/src/css/global.css',
      other: 'mobile',
      sources: ['apps/admin/src/main.ts', 'packages/styles/src/index.ts'],
    },
    {
      app: 'mobile',
      css: 'apps/mobile/src/styles/index.css',
      other: 'admin',
      sources: ['apps/mobile/src/main.ts'],
    },
  ])(
    '$app ignores the other application and Server without disabling its own HMR',
    async ({ app, css, other, sources }) => {
      const httpServer = createHttpServer();
      const handledFiles: string[] = [];
      const server = await createServer({
        configFile: false,
        logLevel: 'silent',
        optimizeDeps: { noDiscovery: true },
        plugins: [
          tailwindcss(),
          {
            name: 'observe-completed-hot-update',
            hotUpdate: {
              order: 'post',
              handler({ file }) {
                handledFiles.push(file);
              },
            },
          },
        ],
        root: resolve(root, `apps/${app}`),
        server: { hmr: { server: httpServer }, middlewareMode: true },
      });
      const client = server.environments.client;
      if (!client) {
        await server.close();
        throw new Error('Vite client environment is required for HMR');
      }
      const send = vi.spyOn(client.hot, 'send');
      try {
        await server.transformRequest(`/@fs/${resolve(root, css)}`);
        const foreignFiles = [
          `apps/${other}/src/main.ts`,
          'apps/server/fission-bootstrap/src/main/java/com/gnilc/fission/FissionBootApplication.java',
          'apps/server/logs/fission.log',
        ];
        for (const file of foreignFiles) {
          const absoluteFile = resolve(root, file);
          handledFiles.length = 0;
          send.mockClear();
          // Feed a filesystem change into Vite's real HMR pipeline after its
          // real Tailwind scan has built the dependency graph.
          server.watcher.emit('change', absoluteFile);
          await vi.waitFor(() => expect(handledFiles).toContain(absoluteFile));
          expect(send).not.toHaveBeenCalledWith(
            expect.objectContaining({ type: 'full-reload' }),
          );
          expect(send).not.toHaveBeenCalledWith(
            expect.objectContaining({ type: 'update' }),
          );
        }

        for (const file of sources) {
          handledFiles.length = 0;
          send.mockClear();
          const sourceFile = resolve(root, file);
          server.watcher.emit('change', sourceFile);
          await vi.waitFor(() => expect(handledFiles).toContain(sourceFile));
          expect(send).toHaveBeenCalledWith(
            expect.objectContaining({ type: 'full-reload' }),
          );
        }
      } finally {
        send.mockRestore();
        await server.close();
        httpServer.close();
      }
    },
    30_000,
  );
});
