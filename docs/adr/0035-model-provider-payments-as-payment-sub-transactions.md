---
status: accepted
---

# Model Provider payments as Payment Sub-Transactions

Represent each verified, actionable payment beneath a Payment Transaction as an immutable Payment Sub-Transaction identified by the local Payment Transaction Number, Collection Payment Type, Provider Payment Number when available, final outcome, and exact Provider Amount. Store the two-place Collection Posting Amount separately as described in ADR-0036. A Collection Payment Sub-Transaction is `INITIAL` or `REPEAT`; a Transfer Payment Sub-Transaction has no Collection Payment Type and carries one final `SUCCEEDED` or `FAILED` outcome.

Payment Sub-Transaction persistence deliberately exposes insert and identity lookup only. It has no business update or deletion path and therefore omits the repository-wide mutable-record fields used by ordinary entities; this narrow exception preserves the accepted payment fact as immutable evidence.

Provider Callback Deliveries remain independent diagnostic records. Repeated deliveries of the same Provider payment reuse one Payment Sub-Transaction, while a distinct SHPay `reference` creates a distinct REPEAT payment even after the parent Payment Transaction is `COMPLETED`. SHPay requires `reference` for every actionable payment. NekPay and WatchPay use Collection `orderNo` or Transfer `tradeNo`, and Suppay uses `ptOrderNo`; these values also remain their parent Provider Transaction Numbers because those protocols currently permit one payment per parent order.

| Provider | Collection Provider Transaction Number | Collection Payment Number | Transfer Provider Transaction Number | Transfer Payment Number |
| --- | --- | --- | --- | --- |
| SHPay | `transNo` | `reference` | `transNo` | `reference` |
| NekPay | `orderNo` | `orderNo` | `tradeNo` | `tradeNo` |
| WatchPay | `orderNo` | `orderNo` | `tradeNo` | `tradeNo` |
| Suppay | `ptOrderNo` | `ptOrderNo` | `ptOrderNo` | `ptOrderNo` |

Lock the parent Payment Transaction before resolving Sub-Transaction identity. One parent may have at most one successful INITIAL Collection and one final Transfer result; every REPEAT Collection requires a Payment Number and is unique within its parent. An exact retry is duplicate, while the same identity carrying a different Payment Number, Provider Amount, or outcome is conflict. Admin Deposit Completion creates INITIAL with no Payment Number, and Admin Transfer Reconciliation creates a final Transfer result with no Payment Number; a later matching Provider result is duplicate, captures the previously absent Provider Transaction Number, and a differing amount or outcome is conflict.

Any Transfer workflow that must lock both records acquires the Payment Transaction before the Withdrawal. Provider callbacks and synchronous initiation results therefore share one lock order and cannot form a Transaction/Withdrawal deadlock cycle.

Store cumulative successful Collection amount on Deposit as Paid Amount. Every new successful Collection Sub-Transaction atomically accumulates its Collection Posting Amount in Paid Amount, Customer Balance and Customer Deposit Total, with corresponding Ledger evidence and Referral Rewards. A posting rounded to zero preserves the successful payment and qualification but skips monetary increments and zero Ledger entries. Deposit Gift is applied exactly once when Paid Amount first crosses Deposit Principal. INITIAL success immediately marks the Payment Transaction `COMPLETED` and Deposit `PAID`, independent of the Gift threshold; REPEAT success never changes those parent states.

The successfully applied INITIAL Collection Payment Sub-Transaction marks its Deposit `PAID` and permanently establishes an Ever-Deposited Customer by changing the owning Customer's `ever_deposited` fact from false to true in the same transaction. A paid Deposit is sufficient durable evidence of this Customer fact, including a positive Provider payment whose posting rounds to zero. Existing first-deposit direct qualification and automatic tier progression still run; zero reward does not skip qualification. An idempotent deployment reconciliation may set it to true for pre-existing Customers with a `PAID` Deposit, but never resets it to false or reconstructs Qualified Direct Referral state, Referral Tier progression, or historical rewards.

Customer Balance Ledger references identify owning business records rather than Payment Transactions: Deposit, Deposit Gift, and Deposit-funded Referral Reward entries reference Deposit ID, while Withdrawal entries reference Withdrawal ID. Remove the generic unique Customer/type/reference tuple because one Deposit intentionally produces multiple entries of the same type; owning workflows and Payment Sub-Transaction identity enforce idempotency. Customer Balance remains the authoritative snapshot and every balance change still commits atomically with Ledger evidence.

This ADR partially supersedes ADR-0024's Collection Callback Processor and Transfer Callback Processor seam; callback routing, immutable snapshots, raw Servlet exchange ownership, and Strategy-owned acknowledgements remain accepted. It also supersedes ADR-0032's generic Ledger uniqueness decision while preserving its snapshot-plus-ledger dual-write decision.

Provider `PROCESSING`, non-actionable Collection failure, and `REFUNDED` deliveries do not create Payment Sub-Transactions in the current scope. They are durably classified in Provider Callback Log, and no automatic Deposit reversal is introduced.
