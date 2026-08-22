---
status: accepted
---

# Model append-only audit rows without update or delete fields

Customer Balance Ledger, Provider Callback Log, Setting Log, and Withdrawal Recipient Change Log rows are append-only application evidence rather than mutable management resources. Their application boundaries create and query records but expose no update or delete workflow; the database has no trigger-based immutability layer.

These models retain a UTC creation time and omit logical-deletion and modification-time fields because no application lifecycle operation uses them. This decision is a narrow lifecycle-field override of backend rule [`MOD-001`](../../.coding/backend/standard/rules.md) for append-only audit or evidence BOs; it does not define the models' other structural requirements, and mutable persistent resources continue to follow `MOD-001` in full.
