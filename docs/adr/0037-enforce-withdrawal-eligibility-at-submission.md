---
status: accepted
---

# Enforce Withdrawal Eligibility at submission

A successful Purchase permanently grants Withdrawal Eligibility in the same transaction that creates the order. Order expiry never revokes it; historical orders supply the migration backfill.

Withdrawal submission checks the persisted Customer fact on the Server and uses the existing error response when it is absent. Mobile presents that response rather than maintaining a second eligibility state.

Persisting the monotonic fact avoids an expiry-sensitive Market query on each Withdrawal, at the cost of a transactional update during Purchase. Submission locks the Customer before creating the new Withdrawal because no owning Withdrawal record exists yet; balance mutation and Ledger evidence still use the shared balance-movement boundary.
