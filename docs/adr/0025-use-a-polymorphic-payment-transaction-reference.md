---
status: accepted
---

# Use a polymorphic Payment Transaction reference

A Payment Transaction identifies its owning record through `type` and `ref_id`. Business type (`DEPOSIT` or `WITHDRAWAL`) is distinct from Provider operation (`COLLECTION` or `TRANSFER`), with the corresponding mapping enforced in the database.

The reference has no foreign key to the two possible owner tables. Application workflows validate the owner and enforce at most one Collection transaction per Deposit and one active Transfer Attempt per Withdrawal. This gives payments one common reference shape at the cost of application-owned relationship validation.

[ADR-0027](0027-allow-sequential-transfer-attempts-per-withdrawal.md) removed the former database `(type, ref_id)` uniqueness to allow sequential Withdrawal attempts.
