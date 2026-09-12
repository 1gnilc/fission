---
status: superseded by ADR-0027
---

# Claim Transfer Initiation before Provider I/O

Historical decision: one Withdrawal used a single transaction, claimed before Provider I/O; uncertain initiation remained in `TRANSFERRING` until callback or reconciliation.

[ADR-0027](0027-allow-sequential-transfer-attempts-per-withdrawal.md) replaced this lifecycle with sequential attempts and separate initiation, acknowledged-transfer, and retry-pending states.
