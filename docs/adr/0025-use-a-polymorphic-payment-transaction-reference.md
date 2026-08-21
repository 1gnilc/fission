---
status: accepted
---

# Use a polymorphic Payment Transaction reference

Relate a Payment Transaction to its owning business record through non-null `type` and `ref_id` fields rather than separate `deposit_id` and `withdrawal_id` columns. Payment Transaction Type is `DEPOSIT` or `WITHDRAWAL`; Payment Operation remains the independent Provider-facing classification `COLLECTION` or `TRANSFER`. Enforce the current mappings `DEPOSIT -> COLLECTION` and `WITHDRAWAL -> TRANSFER`, and enforce uniqueness of `(type, ref_id)` so one business record has at most one Payment Transaction.

This polymorphic reference intentionally removes database foreign keys from `nv_payment_transaction` to the two business tables. The application must validate that the referenced business record exists and has the matching type before creating or processing a Payment Transaction. The database remains authoritative for the type-operation mapping, the unique business reference, and the globally unique Payment Transaction Number.

Keep the full `operation` field name in Java, TypeScript, APIs, and SQL; do not abbreviate it as `opt`. Payment Transaction Type describes which business resource owns the transaction, while Payment Operation describes what the Payment Provider does.

ADR-0027 supersedes only this ADR's `(type, ref_id)` uniqueness and one-transaction-per-Withdrawal decision. The polymorphic `type + ref_id` reference and independent Payment Operation remain accepted.
