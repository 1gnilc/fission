---
status: accepted
---

# Separate platform amounts from original Provider amounts

Ordinary Platform Amounts use at most two effective fractional digits. SQL uses DECIMAL(19,2), preserving seventeen integer digits; Java calculations use BigDecimal. Withdrawal and Transfer retain their whole-NGN constraints. The previous six-place platform representation is superseded: external protocol precision must not define Customer Balance, Ledger, Deposit totals, or Market amounts.

Every unique successful Collection stores its exact Provider Amount in Payment Sub-Transaction provider_amount (DECIMAL(23,6)) and its Collection Posting Amount in amount (DECIMAL(19,2)). The owning payment application computes amount once with HALF_UP to two places. Duplicate and conflict checks compare the original Provider Amount: different original payments do not become equal merely because they round to the same posting. Accumulation, Gift thresholds, Customer Deposit Total and Referral Reward bases all use posted amount. The parent Payment Transaction amount remains its initiation amount.

A positive Provider Amount can round to zero. Preserve the successful payment, INITIAL completion and existing first-deposit qualification, but create no zero Ledger Entry, monetary increment, Gift or Reward. There is no Collection minimum top-up; the existing Work earning minimum of 0.01 remains specific to Work. ADR-0035 owns the transaction and identity details.

Amounts and percentages cross application JSON boundaries as decimal strings. VO properties remain BigDecimal and use FormatBigDecimal; output is plain notation with at least two digits, preserving extra precision for explicit external facts. Provider wire contracts remain Adapter-owned. Merchant available_balance stays DECIMAL(23,6), and SHPay Collection continues to accept at most four effective fractional digits.

Frontends keep decimal strings through API, state and complete editing values. Calculation uses the shared decimal.js constructor, with precision 80 for current amount/rate products and SQL aggregates; business rounding is explicit. Java DecimalUtils provides effective-place checks and lossless numeric/fixed/trimmed formatting. The frontend decimal module owns the configured constructor together with these helpers and their default, exposed through @vben/utils/decimal. Zero decimal places is valid; formatting never silently rounds. Decimal objects do not retain trailing-zero scale; use textual formatting when fixed digits are needed.

Existing data must pass a read-only lossless preflight before narrowing. Save each old Payment Sub-Transaction amount into provider_amount first. Any nonzero sub-cent history blocks automatic migration and requires a separately reviewed, relationship-aware data decision; do not independently round balances and ledgers. Migration runs while writers are stopped because MySQL DDL implicitly commits.

The implementation scope and special-field inventory are recorded in [the joint 16/17 spec](../refactoring/unified-money-design.md).
