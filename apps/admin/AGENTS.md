# Admin instructions

## Application boundaries

- Resolve server-provided navigation through the `views/**/*.vue` page map. Use access codes for action visibility and enforce permissions on the Server.
- Keep session and runtime APIs in `src/api/core` and management APIs in `src/api/system`.
- Reuse the shared request client, `#/adapter/form`, `useVbenDrawer`, `useVbenForm`, `useVbenVxeGrid`, and `VbenTableAction` where applicable.
- Preserve API types and precision for IDs, money, instants, and time zones. Format values at the presentation boundary.
- Use stable business identities as keys for mutable lists, trees, and tables.
- Handle authentication, locale selection, and common request errors in the shared client or application boundary. Display each failure once.
- On save failure, keep the editor open and preserve retryable input. Emit success and refresh only after the save succeeds.

## Verification

- Use `pnpm format` and `pnpm lint` at the repository root. Check for unrelated formatting changes.
- Use `pnpm --filter=@app/admin run typecheck` and `pnpm test:admin`. Include `pnpm test:workspace` for shared frontend packages or root tooling.
- Run `pnpm build:admin` when changes affect bundling or route resolution.
