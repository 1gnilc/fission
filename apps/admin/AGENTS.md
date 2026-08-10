# Admin Application Instructions

## Mandatory Frontend Coding Standard

- All code under `apps/admin` must follow the offline coding standard at [`../../.coding/frontend/`](../../.coding/frontend/README.md).
- Read its `README.md` and applicable files under `standard/` before implementation or review. Treat `standard/` as the authoritative source; examples, templates, references, and checklists explain or apply those rules but do not override them.
- Admin-specific domain context and ADRs may add to or override the portable standard when they document an explicit business or architectural constraint.

## Domain

- Read [`CONTEXT.md`](CONTEXT.md) and the relevant ADRs in the root [`docs/adr/`](../../docs/adr/) before changing administrator, RBAC, menu, or dynamic internationalization behavior.
- The server owns authorization and business invariants. UI access-code checks control action visibility only.

## UI Changes

- Keep Message Key persistence separate from the enclosing business-resource save, as defined by the relevant ADRs.
