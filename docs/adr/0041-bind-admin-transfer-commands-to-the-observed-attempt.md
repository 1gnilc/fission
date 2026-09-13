---
status: accepted
---

# Bind Admin Transfer commands to the observed Attempt

Admin retries and manual acknowledgement/success/failure confirmations carry an expected Payment Transaction Number in addition to the Withdrawal ID. The Server locks that exact Attempt and verifies ownership and state; it never resolves a stale command to a replacement Attempt. Existing same-Attempt final-result idempotency remains valid. A client-side refresh alone cannot prevent the race between inspecting evidence and executing a command.

Manual confirmation evidence and recipient-change reasons are optional, with a 500-code-point limit when present. Rejection and termination remain distinct required explanations belonging to the Withdrawal; a failed Attempt does not terminate the Withdrawal or release its hold. The first manual acknowledgement records its Admin, time, and optional evidence independently from completion evidence, and repeated acknowledgement does not overwrite it. Recipient changes still retain their operator and before/after snapshots without a reason.

The Admin and Server must be deployed together for the required `expectedTransactionNo` command field. Existing databases first run `apps/server/deploy/migrations/20260913-withdrawal-operation-evidence.sql`; new installations use the current deployment schema. This refines ADR-0027's sequential Attempt model without changing Provider callbacks or automatic outcomes.
