---
status: accepted
---

# Own Compute Wallet administration in its module

Compute Wallet owns its Admin pages, HTTP entry points, tier definitions and validation, configuration workflow, settlement, and tests. General Setting storage provides typed reads, atomic updates and audit evidence; it accepts module-owned key definitions and their historical audit names without importing Compute Wallet business types. Keeping shared storage does not make the Setting business group the owner of the wallet workflow.

Place records and configuration under an independent Compute Wallet navigation directory. Preserve the already independently granted record-viewing and financial-rule-management duties as `compute-wallet:record:view` and `compute-wallet:setting:manage`, each usable with the Admin baseline. Move wallet targets out of the Finance and Setting management allowlists; a record viewer gains no configuration writes, and a configuration manager gains no record-viewing authority implicitly.

The upgrade renames the existing record role without replacing its identity, transfers current financial-rule managers' wallet capabilities to the dedicated configuration role, changes configuration permission targets in place, and supplies the new menu ancestor to existing wallet menu grants. Custom Roles retain their permission identities, and account effective permissions retain their previous meaning. Configuration values, immutable Setting Logs, wallet balances, and earning records are preserved. This replaces the shared Setting administration ownership described in ADR-0049 while retaining its tier and settlement rules.
