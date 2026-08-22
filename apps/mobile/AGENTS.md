# Mobile Application Instructions

## Scope

- Build Mobile as a standard Vue 3, TypeScript, Vite, and Vant application.
- Keep Customer terminology aligned with the root [`CONTEXT.md`](../../CONTEXT.md), the Customer Platform [`CONTEXT.md`](CONTEXT.md), and the relevant ADRs. Read the [`Shared Server Vocabulary`](../server/CONTEXT.md) when changing shared backend boundaries and the Admin context when changing operator-managed behavior.
- Keep files, names, and public interfaces concise, explicit, and consistent with adjacent repository code.

## Boundaries

- Use Vant as the only UI component library.
- Keep routes static and client-side. Do not add authentication router guards or backend route generation.
- Mark protected pages with `meta.requiresAuth: true`.
- Keep the global login prompt derived from the current route and authentication state; do not copy route state into a Store.
- Do not depend on Admin layouts, adapters, stores, dynamic locales, or UI packages.
- Keep Mobile preferences in its own typed Pinia store and persist them through the existing Mobile Pinia persistence setup. Do not depend on `@vben/preferences` or add Admin preference fields, UI, layout, or theme behavior.
- Keep the Mobile `vue-i18n`, Vant, and Day.js locale pipeline local to the application. Do not depend on `@vben/locales` or add Admin dynamic messages.
- Reuse only UI-independent workspace capabilities at concrete Mobile use sites, as bounded by [ADR-0013](../../docs/adr/0013-keep-mobile-independent-from-admin-application-infrastructure.md). Do not import Admin application infrastructure merely because a workspace package exists.

## Dependencies

- Add dependencies only for an implemented Mobile use case.
- Use workspace packages and root catalog versions.
- Keep Vant components, function APIs, and styles on-demand through the configured resolvers.

## Vite

- Keep Mobile-only build-time and toolchain modules under the top-level `internal/` directory, separate from browser runtime code in `src/`. Each capability owns one cohesive subdirectory so future modules can sit beside `internal/vite-config/` without expanding `vite.config.ts`.
- Keep `vite.config.ts` as the thin entry point for `internal/vite-config/`. That module owns Mobile environment conversion, Vite plugins, dev-server behavior, and build configuration.
- Declare Mobile environment variables through the canonical environment type used by both `ImportMetaEnv` and the Vite loader. Add later Vite build capabilities, such as obfuscation, inside `internal/vite-config/` only when a current requirement needs them.

## Money

- Keep API monetary values as decimal strings. Reuse the integer helpers in `src/utils/money.ts` for comparison, arithmetic, and formatting; do not convert money to floating-point `Number` values.

## Styling

- All files under `apps/mobile/src/**` are project-owned for the root BEM rule. Apply BEM to new or changed semantic classes as defined there; do not rename an untouched existing class solely for compliance.
- Use Sass nesting such as `&__element` and `&--modifier` when it makes the BEM relationship clearer.
- Reserve camelCase for TypeScript and JavaScript identifiers; do not use it as an alternate CSS class convention.
- Use Tailwind utilities only when the element has no meaningful semantic class name; prefer component styles for reusable component structure and states.

## Verification

- Run Mobile type checking with `pnpm --filter=@app/mobile run typecheck`.
- Run Mobile tests with `pnpm test:mobile`.
- Run the production build with `pnpm build:mobile` when the change can affect bundling, routes, or on-demand component resolution.
