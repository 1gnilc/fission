---
status: superseded by ADR-0027
---

# Claim Transfer Initiation before Provider I/O

Complete local Payment Bank, Payment Channel, command, and snapshot validation while a Withdrawal remains `APPROVED`. Create or reuse its sole `IN_PROGRESS` Payment Transaction, then use a conditional state update from `APPROVED` to `TRANSFERRING` as the exclusive claim that authorizes one caller to invoke the Payment Channel Strategy. Commit that claim before performing Provider HTTP I/O; never hold a database transaction open while waiting for the Provider.

Only failures before the claim leave the Withdrawal `APPROVED` and retryable. Once claimed, every synchronous rejection, transport failure, timeout, or process interruption leaves it `TRANSFERRING` with a sanitized initiation error until a verified callback or explicit Admin reconciliation establishes the final outcome. A callback may complete while the synchronous request is still running, so the later synchronous handler must use conditional updates and must never overwrite `PAID` or `TRANSFER_FAILED`.

`PAID` and `TRANSFER_FAILED` are mutually exclusive final Withdrawal states. Neither can transition to the other. Entering `TRANSFER_FAILED` performs the previously defined one-time Withdrawal Release; a later contradictory Provider notification is an operational incident rather than an automatic state correction.
