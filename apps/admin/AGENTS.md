# Admin Application Instructions

## Shared Frontend Standard

- Before writing, changing, or reviewing frontend code, read and follow the portable [`Frontend Coding Standard`](../../.coding/frontend/README.md). All rules under its `standard/` directory apply to Admin code.
- This file contains only Admin-specific additions and overrides. When an Admin-specific rule or an accepted ADR conflicts with the portable standard, the Admin-specific rule or ADR takes precedence.
- The root `AGENTS.md` definition of project-owned, new or changed, and semantic CSS classes overrides only the applicability scope of frontend rules `NAM-019` and `STY-001`; every class within that scope still follows their BEM syntax.

## Domain

- Read the root [`CONTEXT.md`](../../CONTEXT.md), this module's [`CONTEXT.md`](CONTEXT.md), and the relevant ADRs before changing Admin behavior.
- Also read the Customer Platform [`CONTEXT.md`](../mobile/CONTEXT.md) when Admin manages Customer identity, editorial content, finance, market, referral, or customer-facing Setting behavior; read the [`Shared Server Vocabulary`](../server/CONTEXT.md) for shared backend boundaries.
- The server owns authorization and business invariants. UI access-code checks control action visibility only.

## Application Boundaries

- Treat the Server-provided Current Admin Navigation Route Tree as the source of Admin navigation. Route components must remain resolvable through the existing `views/**/*.vue` page map.
- Keep runtime/session APIs under `src/api/core` separate from management-resource APIs under `src/api/system`; their similar resource names do not make them interchangeable.

## UI Changes

- Keep Dynamic I18n Message persistence separate from the enclosing business-resource save, as defined by the relevant ADRs. The business resource still persists its Message Key reference through its own save operation.

## Verification

- Run repository formatting with `pnpm format` when Admin files require formatting, then inspect the resulting diff for unrelated changes.
- Run repository lint with `pnpm lint`; Admin does not expose package-local formatter or lint scripts.
- Run Admin type checking with `pnpm --filter=@app/admin run typecheck`.
- Run Admin-only tests with `pnpm test:admin`; Admin does not currently expose a package-local `test` script. Run `pnpm test:workspace` when a change also affects shared frontend packages or root tooling.
- Run the production build with `pnpm build:admin` when the change can affect bundling or route resolution.
