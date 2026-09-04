# Agent Instruction Files

This repository uses two agent-facing file types: `AGENTS.md` for working and implementation instructions, and `CONTEXT.md` for domain language and boundaries. It does not maintain a separate cross-repository instruction bundle. Stable execution rules belong in the applicable `AGENTS.md`; linked guides contain only topic-specific operational detail. Tool-specific instruction files and localized mirrors are intentionally omitted so rules and terms have one canonical owner; translate explanations in the working conversation rather than maintaining `*_zh-CN.md` copies.

Keep one pair at the repository root and one pair for each independently managed large module. Current large modules are `apps/admin`, `apps/mobile`, and `apps/server`; their internal feature and Maven subdirectories do not receive additional instruction files.

System, developer, organization, and user-prompt instructions remain outside this repository chain and take precedence when the agent host defines them as higher priority.

## Repository Authority And Conflicts

- The root `AGENTS.md` defines repository-wide working rules. The nearest applicable module `AGENTS.md` adds to them and overrides a conflicting root rule for that subtree.
- Topic-specific guides linked by an applicable `AGENTS.md` are authoritative only for their declared subject. They support the instruction chain without becoming additional instruction-discovery files or restating stable rules.
- An accepted ADR owns a durable architectural decision within its stated scope. Express the decision directly rather than defining it as an exception to a generic implementation shape.
- `CONTEXT.md` owns canonical domain language rather than execution rules. If requested behavior conflicts with a Context definition or an accepted ADR, surface the conflict instead of silently choosing one source.
- Reading order is not a second precedence system: use it to collect the applicable sources, then resolve conflicts by the authority rules above.

## Codex

Codex builds its instruction chain once per run:

1. It reads `AGENTS.override.md` or `AGENTS.md` from the Codex home directory, using the first non-empty file.
2. It walks from the project root to the current working directory.
3. In each directory it selects at most one file: `AGENTS.override.md`, then `AGENTS.md`, then configured fallback names.
4. It concatenates selected files from broadest to nearest; later, nearer instructions override conflicting earlier instructions.

A nested file below the current working directory is not part of that initial chain. When Codex starts at the repository root and later works in a module, this repository's root instruction explicitly requires it to inspect the nearer `AGENTS.md` before editing that subtree.

Official reference: [Custom instructions with AGENTS.md](https://learn.chatgpt.com/docs/agent-configuration/agents-md).

## Claude Code

Claude Code officially discovers `CLAUDE.md`, not `AGENTS.md`. This repository intentionally does not maintain `CLAUDE.md`, so Claude Code has no repository-native automatic instruction chain here; start it with an explicit instruction to read the applicable root and nested `AGENTS.md` files, or configure that behavior outside the repository.

If tool-specific `CLAUDE.md` files are introduced later, Claude Code loads managed policy and user instructions first, then the project hierarchy from the filesystem root to the working directory; descendant files load lazily. They must not copy rules already owned by `AGENTS.md`.

Official reference: [How Claude remembers your project](https://code.claude.com/docs/en/memory#agentsmd).

## CONTEXT.md And ADRs

Neither Codex nor Claude Code gives `CONTEXT.md` or ADRs built-in precedence. They are read because the applicable `AGENTS.md` or an explicit task instruction tells the agent to do so.

The repository-defined reading order is:

1. Applicable root and nested `AGENTS.md` instructions.
2. Root [`CONTEXT.md`](../../CONTEXT.md) index.
3. Relevant module `CONTEXT.md` files.
4. Relevant ADRs from the root [`docs/adr/`](../adr/).
5. Task-specific guides such as the testing guide.

The root context is an index and relationship map; module context files describe business-context vocabularies or explicitly shared vocabulary. A nearer context does not override an unrelated parent context, and vocabulary ownership follows the affected behavior rather than the physical location of its implementation. Read every glossary involved in a cross-context change.

## Nested Example

```text
repo/
├── AGENTS.md                 # shared repository rules
├── CONTEXT.md                # context index and relationships
└── apps/admin/
    ├── AGENTS.md             # Admin-only additions or overrides
    └── CONTEXT.md            # Admin domain vocabulary, read by instruction
```

For work launched in `apps/admin`, Codex orders global -> root -> Admin instructions. After those instructions apply, the repository-defined context order is root index -> Admin context -> relevant ADRs. Other agents must reproduce that sequence explicitly if they do not support `AGENTS.md` discovery.
