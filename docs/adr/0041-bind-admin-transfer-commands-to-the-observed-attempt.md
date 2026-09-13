---
status: accepted
---

# Bind Admin Transfer commands to the observed Attempt

A Withdrawal can acquire a replacement Transfer Attempt while an administrator still holds evidence for an earlier one. Resolving a command from the Withdrawal ID alone could apply that administrator's decision to a different Attempt. This follows from the sequential Attempt model in [ADR-0027](0027-allow-sequential-transfer-attempts-per-withdrawal.md).

Admin retry and manual acknowledgement, success, and failure commands therefore identify the expected Attempt by its immutable Payment Transaction Number, in addition to the Withdrawal ID. The Server locks that exact Attempt and verifies ownership and state before applying the command. It never substitutes the current or latest Attempt for the specified target, and preserves existing same-Attempt idempotency and conflict semantics.

A client-side refresh before submission cannot close the race between reading evidence and executing a command, so target validation belongs inside the Server transaction. Requiring the expected transaction number changes the Admin command contract: callers must supply the Attempt identity they observed.
