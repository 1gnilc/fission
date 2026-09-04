# Admin Application Instructions

## Domain

- Read the root [`CONTEXT.md`](../../CONTEXT.md), this module's [`CONTEXT.md`](CONTEXT.md), and the relevant ADRs before changing Admin behavior.
- Also read the Customer Platform [`CONTEXT.md`](../mobile/CONTEXT.md) when Admin manages Customer identity, editorial content, finance, market, referral, or customer-facing Setting behavior; read the [`Shared Server Vocabulary`](../server/CONTEXT.md) for shared backend boundaries.
- The server owns authorization and business invariants. UI access-code checks control action visibility only.

## Application Boundaries

- Treat the Server-provided Current Admin Navigation Route Tree as the source of Admin navigation. Route components must remain resolvable through the existing `views/**/*.vue` page map.
- Keep runtime/session APIs under `src/api/core` separate from management-resource APIs under `src/api/system`; their similar resource names do not make them interchangeable.
- Reuse the existing `#/adapter/form`, shared request client, `useVbenDrawer`, `useVbenForm`, `useVbenVxeGrid`, `VbenTableAction`, and adjacent project code at the boundary they own. Do not create a second request, form, Drawer, or Grid lifecycle from a generic template.
- Model IDs, monetary amounts, Instants, time zones, and precision-sensitive values according to their API and ADR transport contracts. Format them only at the presentation boundary.
- Use a stable, unique, immutable business identity as the key for lists, trees, and tables whose items can be inserted, removed, or reordered. Do not substitute an array index or display path.
- Keep authentication, locale selection, and common request-error interpretation in the shared request client or application boundary that owns them. A page must not display the same failure again.

## UI Changes

- Keep Dynamic I18n Message persistence separate from the enclosing business-resource save, as defined by the relevant ADRs. The business resource still persists its Message Key reference through its own save operation.
- A failed save must not show success, emit a success event, refresh as though it succeeded, or close the editable container. Preserve the current input when the established workflow permits retry.

## Verification

- Run repository formatting with `pnpm format` when Admin files require formatting, then inspect the resulting diff for unrelated changes.
- Run repository lint with `pnpm lint`; Admin does not expose package-local formatter or lint scripts.
- Run Admin type checking with `pnpm --filter=@app/admin run typecheck`.
- Run Admin-only tests with `pnpm test:admin`; Admin does not currently expose a package-local `test` script. Run `pnpm test:workspace` when a change also affects shared frontend packages or root tooling.
- Run the production build with `pnpm build:admin` when the change can affect bundling or route resolution.
