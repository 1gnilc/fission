---
status: accepted
---

# Separate platform amounts from original Provider amounts

Ordinary platform amounts use at most two effective fractional digits and SQL `DECIMAL(19,2)`, retaining seventeen integer digits. Withdrawal and Transfer keep whole-NGN constraints. External precision no longer determines platform balance, Ledger, Deposit-total, or Market storage.

Each unique successful Collection retains exact `provider_amount` in `DECIMAL(23,6)` and a separate two-place `amount`, calculated once with `HALF_UP`. Duplicate/conflict checks compare the original Provider Amount; balance credits, accumulation, Gift thresholds, and referral bases use the posted amount. The parent Payment Transaction retains its initiation amount.

A positive payment can round to zero. It remains a successful payment with INITIAL completion and first-deposit qualification, but creates no zero Ledger entry, monetary increment, Gift, or Reward. Collection has no minimum top-up; the Work earning minimum of `0.01` belongs only to Work.

Application amounts and percentages travel as decimal strings, with BigDecimal on Server and decimal.js in frontend calculations. Output uses plain notation with at least two fractional digits and retains explicit external precision. Merchant balance remains `DECIMAL(23,6)`; SHPay Collection accepts at most four effective places. Provider wire formats remain protocol-specific.

This separates auditable external facts from platform accounting and avoids JavaScript floating-point loss. It requires explicit rounding at the posting boundary and decimal-aware calculations; lossless formatting itself does not round.

[Existing-data migration](../../apps/server/deploy/migrations/README.md) preserves original payment amounts before narrowing. Sub-cent history blocks automatic migration and requires a relationship-aware data decision; independent rounding of balances and Ledger entries would break reconciliation.
