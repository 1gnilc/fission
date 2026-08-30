---
status: accepted
---

# Enforce Withdrawal Eligibility at submission

A Customer permanently acquires Withdrawal Eligibility when a successful Purchase creates the Customer's first Earning Product Order. Persist that monotonic fact on the Customer in the same transaction as each successful Purchase, and backfill it from every historical Customer Earning Product Order. Product Order expiry does not revoke the qualification.

The Server enforces Withdrawal Eligibility when the Customer submits a Withdrawal. Do not expose a duplicate eligibility state or add a Mobile precheck that hides or disables Withdrawal based on this rule. Mobile submits through the existing API and presents the backend-owned denial message, whose Chinese guidance is `购买收益产品后才能提现`.

We persist the qualification instead of querying Market orders for every Withdrawal because the fact is monotonic and independent of every later Product Order lifecycle. This keeps the Withdrawal boundary from acquiring an expiry-sensitive Market query and makes the locked Customer record the single request-time source. The tradeoff is a transactional dual write, addressed by setting the marker inside Purchase and backfilling historical orders during migration.

No Withdrawal exists before submission and `nv_withdrawal` deliberately has no Customer foreign key, so submission locks the Customer before creating the new Withdrawal. This is a narrow exception to owning-record-before-Customer lock ordering: the Withdrawal workflow reads the locked record only for Withdrawal Eligibility and related Customer-owned facts, while Customer Balance calculation, mutation, and Ledger evidence remain owned by the Customer Balance Movement module.

We enforce the rule only on the Server because a Mobile-only check can be bypassed and a copied client qualification can become stale. Reusing the existing backend-error presentation path keeps the rule authoritative without adding another API field or Mobile state to synchronize.
