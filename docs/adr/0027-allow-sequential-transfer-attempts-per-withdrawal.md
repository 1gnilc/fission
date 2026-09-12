---
status: accepted
---

# Allow sequential Transfer Attempts per Withdrawal

A Withdrawal may own multiple sequential `TRANSFER` Payment Transactions, each representing one Transfer Attempt with an immutable Payment Channel Snapshot and Payment Transaction Number. At most one attempt may be `IN_PROGRESS`: the application enforces this by locking the Withdrawal and creating or ending an attempt in one database transaction, while Redisson `RLock` prevents overlapping Provider calls for that active attempt. We deliberately remove `(type, ref_id)` uniqueness and do not add generated-column uniqueness; duplicate active attempts are treated as a code or data defect.

`TRANSFER_INITIATING` distinguishes an uncertain synchronous initiation from `TRANSFERRING`, which requires Provider acknowledgement. A conclusively unsuccessful attempt becomes `FAILED` and moves the Withdrawal to non-final `TRANSFER_RETRY_PENDING`, where Admin may change the recipient, choose any enabled Payment Channel, and create a new attempt with a new Payment Transaction Number. Only an explicit Admin termination releases the Withdrawal Hold and enters final `TRANSFER_FAILED`; verified success enters final `PAID`.

Admin review rejection applies to `PENDING` or `APPROVED`. Recipient changes are allowed in those states or `TRANSFER_RETRY_PENDING` only without an active attempt; terminating retry pending also requires no active attempt. Customers have no cancellation workflow, and `REJECTED`, `PAID`, and `TRANSFER_FAILED` are final states.

This supersedes ADR-0026; ADR-0025's database `(type, ref_id)` uniqueness decision for both Payment Transaction Types and its one-transaction-per-Withdrawal decision; and ADR-0024's former rule that resolved a Transfer Payment Channel through Payment Provider and Provider Channel Code snapshotted in the Withdrawal. ADR-0024's Callback Snapshot routing decisions remain accepted.
