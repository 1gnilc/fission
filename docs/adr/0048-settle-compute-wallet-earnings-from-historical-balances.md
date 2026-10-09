---
status: accepted
---

# Settle Compute Wallet earnings from historical balances

Compute Wallet earnings become due once per calendar date after midnight in the Work Schedule Time Zone, beginning on the day after the Customer's first funding; no full 24-hour holding period is required. The settlement date identifies the due date, not the preceding holding date or the eventual execution date, and every calendar day participates independently of the Work Schedule's Allowed Weekdays.

Calculate each settlement from the Compute Wallet Settlement Balance at the start of its date in the Work Schedule Time Zone. Reconstruct that base from funds put in and taken out before the midnight boundary, plus earnings belonging to strictly earlier settlement dates. Attribute transfers by their actual occurrence and earnings by their settlement date, regardless of their eventual credit time; later transfers must not change an earlier date's base, and an earning already present in a historical balance must not be added a second time.

Recover missed settlements in ascending date order, including the recovery day's settlement when due. Preserve the original results of completed dates; use the Earning Rate effective when catch-up executes for dates still awaiting settlement, without reconstructing historical rates. Include each newly calculated two-decimal earning in subsequent dates' calculation bases, so catch-up compounds. Retain each earning's settlement date, actual credit time, calculation balance, and applied rate, and never credit the same Customer and settlement date twice.

Customer funding and taking funds out do not require catch-up first. Compute Wallet Balance remains the authoritative amount actually available to the Customer; the reconstructed settlement base serves only earning calculation, and uncredited earnings cannot be taken out. Each new earning increases both Compute Wallet Balance and Compute Earning Total when credited; later funds taken out do not decrease the total.

This deliberately separates historical balance reconstruction from historical rate reconstruction. It prevents scheduler delays and recovery-time transfer ordering from moving funds into or out of earlier calculation bases, while honoring the current-rate catch-up policy. The cost is retaining enough immutable transfer and settlement evidence to distinguish occurrence, entitlement date, and actual credit without double counting; the current available balance is still a stored snapshot rather than a ledger replay.

Round each daily earning `HALF_UP` to two fractional digits without a minimum earning. A zero result, including one caused by a zero rate, still completes that settlement date permanently; later rate changes do not reopen it. Customer-facing money-movement records contain only nonzero movements, independently of the evidence that a zero-earning date has been settled.
