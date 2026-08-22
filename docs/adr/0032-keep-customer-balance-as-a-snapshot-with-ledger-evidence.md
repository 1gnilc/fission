---
status: accepted
---

# Keep Customer balance as a snapshot with ledger evidence

Treat the Customer's available balance as the authoritative current snapshot and the Customer Balance Ledger as append-only evidence, not as an event stream replayed to derive that balance. Every transaction that changes available balance must atomically update the snapshot and append one or more semantically distinct Ledger Entries whose before-and-after chain reconciles to the net snapshot change; when an owning workflow has a stable business reference, the unique Customer, entry type, and reference tuple rejects duplicate Ledger evidence for that movement, while each intentionally new Admin adjustment receives a new reference.

This avoids reconstructing a high-read, conditionally updated balance from an unbounded ledger while retaining an auditable movement history. The trade-off is an explicit transactional dual-write invariant: a balance update without its evidence, or evidence that does not reconcile to the snapshot, is a consistency defect.
