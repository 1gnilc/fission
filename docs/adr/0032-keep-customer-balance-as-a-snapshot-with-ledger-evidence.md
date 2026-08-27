---
status: accepted
---

# Keep Customer balance as a snapshot with ledger evidence

Treat the Customer's available balance as the authoritative current snapshot and the Customer Balance Ledger as append-only evidence, not as an event stream replayed to derive that balance. Every transaction that changes available balance must atomically update the snapshot and append one or more semantically distinct Customer Balance Ledger Entries whose before-and-after chain reconciles to the net snapshot change; when an owning workflow has a stable business reference, the unique Customer, entry type, and reference tuple rejects duplicate Customer Balance Ledger evidence for that movement, while each intentionally new Admin adjustment receives a new reference.

The existing technical identifier families based on `CustomerLedger` in Java and TypeScript, `customer_ledger` in SQL, and `/customer-ledger` in API paths are stable technical shorthand for Customer Balance Ledger and Customer Balance Ledger Entry. They do not define a separate domain concept and are intentionally retained; domain prose uses the full canonical terms while code and persistence continue to use these stable identifiers.

This avoids reconstructing a high-read, conditionally updated balance from an unbounded ledger while retaining an auditable movement history. The trade-off is an explicit transactional dual-write invariant: a balance update without its evidence, or evidence that does not reconcile to the snapshot, is a consistency defect.

ADR-0035 supersedes this ADR's generic unique Customer, entry type, and Ledger Reference tuple. Payment Sub-Transaction and owning workflow state now enforce idempotency because one Deposit intentionally produces multiple entries with the same business reference. The authoritative balance snapshot and atomic Ledger evidence decisions remain accepted.
