# Mobile Application Instructions

## Scope

- Build Mobile as a standard Vue 3, TypeScript, Vite, and Vant application.
- Keep Customer terminology aligned with the root [`CONTEXT.md`](../../CONTEXT.md), the Customer Platform [`CONTEXT.md`](CONTEXT.md), and the relevant ADRs. Read the [`Shared Server Vocabulary`](../server/CONTEXT.md) when changing shared backend boundaries and the Admin context when changing operator-managed behavior.

## Boundaries

- Use Vant as the only UI component library.
- Keep routes static and client-side. Do not add authentication router guards or backend route generation.
- Mark protected pages with `meta.requiresAuth: true`.
- Keep the global login prompt derived from the current route and authentication state; do not copy route state into a Store.
- Do not depend on Admin layouts, adapters, stores, dynamic locales, or UI packages.
- Keep Mobile preferences in its own typed Pinia store and persist them through the existing Mobile Pinia persistence setup. Do not depend on `@vben/preferences` or add Admin preference fields, UI, layout, or theme behavior.
- Keep the Mobile `vue-i18n`, Vant, and Day.js locale pipeline local to the application. Do not depend on `@vben/locales` or add Admin dynamic messages.
- Keep `@vben/request` independent from Mobile UI and localization. Resolve classified request errors against the current Mobile locale at the application boundary and display them through the Mobile-owned feedback component, as defined by [ADR-0018](../../docs/adr/0018-inject-request-error-messages-at-the-application-boundary.md).
- Reuse only UI-independent workspace capabilities at concrete Mobile use sites, as bounded by [ADR-0013](../../docs/adr/0013-keep-mobile-independent-from-admin-application-infrastructure.md). Do not import Admin application infrastructure merely because a workspace package exists.

## Dependencies

- Use workspace packages and root catalog versions.
- Keep Vant components, function APIs, and styles on-demand through the configured resolvers.

## Vite

- Keep Mobile-only build-time and toolchain modules under the top-level `internal/` directory, separate from browser runtime code in `src/`. Each capability owns one cohesive subdirectory so future modules can sit beside `internal/vite-config/` without expanding `vite.config.ts`.
- Keep `vite.config.ts` as the thin entry point for `internal/vite-config/`. That module owns Mobile environment conversion, Vite plugins, dev-server behavior, and build configuration.
- Declare Mobile environment variables through the canonical environment type used by both `ImportMetaEnv` and the Vite loader. Add later Vite build capabilities, such as obfuscation, inside `internal/vite-config/` only when a current requirement needs them.

## Money

- Keep amount and percentage API/editing values as decimal strings. Calculate with `Decimal` from `@vben/utils/decimal` and use `@vben/utils/decimal-utils` for lossless formatting. `src/utils/money.ts` owns currency presentation only; final chart/progress coordinates may convert to number, while business calculation retains Decimal precision.

## Styling

- Use Sass nesting such as `&__element` and `&--modifier` when it makes the BEM relationship clearer.

## Verification

- Run repository formatting with `pnpm format` when Mobile files require formatting, then inspect the resulting diff for unrelated changes.
- Run repository lint with `pnpm lint`; Mobile does not expose package-local formatter or lint scripts.
- Run Mobile type checking with `pnpm --filter=@app/mobile run typecheck`.
- Run Mobile tests with `pnpm test:mobile`.
- Run the production build with `pnpm build:mobile` when the change can affect bundling, routes, or on-demand component resolution.
