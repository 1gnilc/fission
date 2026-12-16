# Mobile instructions

## Application boundaries

- Use Vue 3, TypeScript, Vite, and Vant. Use Vant as the only UI library and load components, functions, and styles on demand through the configured resolvers.
- Define static client routes. Mark protected pages with `meta.requiresAuth: true`. Keep route state in the router and authentication prompts at the application boundary. Avoid authentication guards and backend-generated routes.
- Keep preferences in the Mobile Pinia store with its existing persistence setup. Keep `vue-i18n`, Vant, and Day.js locale handling local to Mobile.
- Reuse UI-independent workspace packages. Keep Admin layouts, stores, preferences, adapters, and locales out of Mobile.
- Keep `@vben/request` independent of UI and localization. Translate request errors and show feedback at the Mobile application boundary.
- Preserve decimal strings for API money values. Use the integer helpers in `src/utils/money.ts` for comparison, calculation, and formatting. Never convert monetary values to floating-point `Number`.
- Use Sass nesting for BEM selectors when it clarifies the relationship between a block and its elements or modifiers.

## Build tooling

- Use workspace packages and root catalog versions.
- Place build-time modules under `internal/`. Keep `vite.config.ts` thin and put Vite configuration in `internal/vite-config/`.
- Share one environment type between `ImportMetaEnv` and the Vite loader.

## Verification

- Use `pnpm format` and `pnpm lint` at the repository root. Check for unrelated formatting changes.
- Use `pnpm --filter=@app/mobile run typecheck` and `pnpm test:mobile`.
- Run `pnpm build:mobile` when changes affect bundling, routes, or on-demand component resolution.
