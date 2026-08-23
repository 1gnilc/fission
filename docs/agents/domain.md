# Domain Documentation

This repository uses two business contexts plus vocabulary shared by their Server implementation. The root `CONTEXT.md` is their index and relationship map; module `CONTEXT.md` files own their respective glossaries. File location alone does not make any of them automatic agent input or determine vocabulary ownership.

## Reading Order

Before exploring or changing domain behavior:

1. Apply instructions from the root and relevant nested `AGENTS.md` files.
2. Read the root [`CONTEXT.md`](../../CONTEXT.md).
3. Read every module `CONTEXT.md` mapped to the behavior being changed.
4. Read the relevant ADRs in the root [`docs/adr/`](../adr/).

When a task crosses contexts, read each context instead of treating one glossary as a global override.

## Layout

```text
/
├── CONTEXT.md                 # context index and relationships
├── docs/adr/                 # all architectural decisions
├── apps/admin/
│   └── CONTEXT.md            # Admin System language
├── apps/mobile/
│   └── CONTEXT.md            # Customer Platform language
└── apps/server/
    └── CONTEXT.md            # Shared Server Vocabulary
```

## Ownership Routing

- Shared Server Vocabulary owns access, Managed Image, Setting, and request-boundary language used across business contexts; it is not a separate business context.
- Admin System owns operator-facing administration language.
- Customer Platform owns Customer identity, content, finance, market, and referral language, even when the implementation lives in Server or is operated through Admin.
- Cross-context workflows read every owning glossary; a source directory is not a shortcut for choosing only one context.

## Content Boundaries

- The root `CONTEXT.md` only maps vocabulary owners and their relationships. Module `CONTEXT.md` files define stable domain terms in one or two sentences and contain no package layout, class responsibilities, framework rules, API contracts, or implementation recipes.
- `AGENTS.md` records verifiable implementation and workflow instructions for agents.
- ADRs record durable, costly-to-reverse decisions and their rationale. Keep every ADR in the root `docs/adr/`, including decisions scoped to one context.
- Do not copy the same rule or definition into multiple files. Link to its canonical owner.
- Keep only the canonical plain `CONTEXT.md` files; do not maintain localized copies that can drift independently.

## Vocabulary And Conflicts

Use the canonical term from the relevant context in code, tests, issues, and design notes. If a requested change conflicts with an ADR or uses a term differently from its glossary definition, surface the conflict before silently changing the model.

`_Avoid_` lists genuinely discouraged alternative names for the current concept. When another valid canonical term names a different concept that readers may confuse with the current one, use `_Distinct from_` instead; neither marker globally bans a term outside the current definition.
