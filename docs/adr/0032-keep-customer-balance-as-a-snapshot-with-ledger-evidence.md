---
status: accepted
---

# Keep Customer balance as a snapshot with ledger evidence

Customer Balance is the authoritative available snapshot. Every balance change commits atomically with semantically distinct Ledger evidence whose before-and-after chain reconciles to the change.

This avoids replaying an unbounded ledger for frequent balance reads and conditional updates. The trade-off is transactional dual-write consistency: a missing entry or a non-reconciling balance is a defect.

Existing `CustomerLedger`, `customer_ledger`, and `/customer-ledger` identifiers remain technical shorthand for Customer Balance Ledger.

[ADR-0035](0035-model-provider-payments-as-payment-sub-transactions.md) replaced generic Customer/type/reference uniqueness with owning-workflow idempotency, because one Deposit can legitimately generate multiple entries sharing that reference.
