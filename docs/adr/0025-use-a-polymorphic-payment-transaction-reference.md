---
status: accepted
---

# Use a polymorphic Payment Transaction reference

Relate a Payment Transaction to its owning business record through non-null `type` and `ref_id` fields rather than separate `deposit_id` and `withdrawal_id` columns. Payment Transaction Type is `DEPOSIT` or `WITHDRAWAL`; Payment Operation remains the independent Provider-facing classification `COLLECTION` or `TRANSFER`. Enforce the current mappings `DEPOSIT -> COLLECTION` and `WITHDRAWAL -> TRANSFER`. A Deposit still has at most one Collection Payment Transaction through its application workflow, while ADR-0027 permits sequential Transfer Attempts for one Withdrawal.

This polymorphic reference intentionally removes database foreign keys from `nv_payment_transaction` to the two business tables. The application must validate that the referenced business record exists and has the matching type before creating or processing a Payment Transaction. The database remains authoritative for the type-operation mapping and the globally unique Payment Transaction Number. ADR-0027 removed database uniqueness for `(type, ref_id)`, so application workflows own Deposit cardinality and the single-active-attempt invariant for Withdrawal.

Keep the full `operation` field name in Java, TypeScript, APIs, and SQL; do not abbreviate it as `opt`. Payment Transaction Type describes which business resource owns the transaction, while Payment Operation describes what the Payment Provider does.

ADR-0027 supersedes this ADR's database `(type, ref_id)` uniqueness decision for both Payment Transaction Types and its one-transaction-per-Withdrawal decision. The polymorphic `type + ref_id` reference and independent Payment Operation remain accepted.
