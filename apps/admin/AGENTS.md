# Admin Application Instructions

## Shared Frontend Standard

- Before writing, changing, or reviewing frontend code, read and follow the portable [`Frontend Coding Standard`](../../.coding/frontend/README.md). All rules under its `standard/` directory apply to Admin code.
- This file contains only Admin-specific additions and overrides. When an Admin-specific rule or an accepted ADR conflicts with the portable standard, the Admin-specific rule or ADR takes precedence.

## Domain

- Read [`CONTEXT.md`](CONTEXT.md) and the relevant ADRs in the root [`docs/adr/`](../../docs/adr/) before changing administrator, RBAC, menu, or dynamic internationalization behavior.
- The server owns authorization and business invariants. UI access-code checks control action visibility only.

## UI Changes

- Keep Message Key persistence separate from the enclosing business-resource save, as defined by the relevant ADRs.
