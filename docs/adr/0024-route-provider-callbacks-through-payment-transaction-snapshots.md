---
status: accepted
---

# Route Provider callbacks through Payment Transaction snapshots

Collection and Transfer callbacks carry the local Payment Transaction Number in their route. The Server resolves the matching operation and immutable Payment Channel Snapshot before selecting the Provider strategy. Callback payload fields cannot select the verifier because they are not yet trusted.

Both GET and POST remain supported for Provider transport compatibility. The strategy receives the untouched request, verifies it with the operation-specific snapshot credentials, and owns the Provider acknowledgement; failures before strategy selection receive a generic routing rejection. This preserves Provider-specific parsing and avoids two layers writing competing responses.

Collection and Transfer retain distinct protocol handling. Their verified results enter [Payment Sub-Transaction application](0035-model-provider-payments-as-payment-sub-transactions.md), which replaced the former callback-processor boundary.

[ADR-0027](0027-allow-sequential-transfer-attempts-per-withdrawal.md) replaced the former Withdrawal-level channel selection: each attempt freezes the channel selected for that attempt. Existing callback snapshots remain authoritative after channel edits.
