---
status: accepted
---

# Model append-only audit rows without update or delete fields

`WithdrawalRecipientChangeLogBo` is an append-only application log row rather than a mutable management resource. The owning service only creates records and exposes no update or delete workflow. The table deliberately has no database triggers, so direct SQL maintenance remains available. The model keeps an explicit UTC `create_time`, set by the owning transaction, and omits logical-deletion and modification-time fields because the application has no lifecycle operation that uses them.

This decision is a narrow override of backend rule `MOD-001` for application-level append-only audit/evidence BOs. Mutable persistent resources continue to follow `MOD-001` in full.
