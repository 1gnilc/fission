---
status: accepted
---

# Model append-only audit rows without update or delete fields

Customer Balance Ledger, Provider Callback Log, Setting Log, and Withdrawal Recipient Change Log rows are append-only application evidence rather than mutable management resources. Their application boundaries create and query records but expose no update or delete workflow; the database has no trigger-based immutability layer.

These models retain a UTC creation time and omit logical-deletion and modification-time fields because no application lifecycle operation uses them. Mutable persistent resources define their fields from their own lifecycle; this decision applies only to the append-only audit and evidence rows named above.
