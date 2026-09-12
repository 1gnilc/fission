# Mobile Development

Mobile uses Vue, TypeScript, Vite, Vant, and local Pinia preferences and localization. It shares UI-independent utilities with the workspace and owns its application infrastructure independently of Admin.

- Routes are static. `meta.requiresAuth` participates in the global login prompt derived from route and session state; this is not a redirect-based authentication guard.
- Vant components and styles use the configured on-demand resolvers.
- Build tooling lives in `internal/`; browser runtime code lives in `src/`.
- `@vben/utils/decimal` supplies the configured Decimal constructor and decimal helpers. `src/utils/money.ts` handles currency display; the decimal transport decision is in [ADR-0036](../../docs/adr/0036-separate-platform-amounts-from-provider-amounts.md).
