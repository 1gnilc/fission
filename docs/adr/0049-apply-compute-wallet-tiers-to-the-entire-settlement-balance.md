---
status: accepted; administration ownership superseded by ADR-0050
---

# Apply Compute Wallet tiers to the entire settlement balance

Replace the global single Compute Wallet Earning Rate with Admin-maintained Compute Wallet Earning Tiers, each consisting of a minimum balance and a daily percentage. Select the tier with the greatest minimum balance less than or equal to the Compute Wallet Settlement Balance and apply its percentage to the entire balance. Reaching a threshold enters that tier immediately; the next greater threshold supplies an exclusive upper boundary, and the highest configured tier has no upper limit. Operators may add, edit, and remove tiers; the example thresholds and percentages are illustrative rather than initial business values.

An empty configuration is valid. When no threshold is less than or equal to the calculation balance, the earning rate is zero; this is the defined financial rule rather than a configuration failure. A zero-threshold tier is optional and may be removed. Thresholds are distinct non-negative Platform Currency amounts with at most two fractional digits; each percentage independently retains the existing range of zero inclusive to 100 exclusive and at most two fractional digits, with no requirement that rates increase with thresholds.

This chooses whole-balance tier selection over marginal calculation across balance segments: a settlement balance of 300,000 with thresholds of 0 at 1% and 200,000 at 2% earns 6,000 rather than 4,000. The rate changes for the whole balance when it crosses a threshold, and each settlement remains explainable by its retained calculation balance and one exact applied percentage. Historical settlement-balance reconstruction remains owned by [ADR-0048](0048-settle-compute-wallet-earnings-from-historical-balances.md).

Preserve the existing per-Customer catch-up configuration boundary: read the complete current tier configuration once when that Customer's settlement begins, then select a tier independently for each due date's historical settlement balance. Earlier dates' rounded earnings contribute to later dates' bases and can move them into another tier. Completed dates retain their original results; zero earnings, including those caused by an empty configuration or an ineligible balance, permanently complete their dates under ADR-0048. Continue retaining the actual applied percentage on each earning, without reconstructing past configurations or changing earlier records.

On upgrade, convert the existing single percentage into one zero-threshold tier with that same percentage, preserving the current earning level until an operator saves a different schedule. New installations start with an empty configuration, retaining the existing zero-earning default. Record each saved configuration change through Setting Log evidence; [ADR-0050](0050-own-compute-wallet-administration-in-its-module.md) owns the independent administration capability and its access migration. Tier maintenance does not introduce manual settlement.

Mobile presents the rate selected from the current Compute Wallet Balance and current tier configuration, with a view of every configured tier and an indication of the currently eligible tier. This presentation is distinct from historical records, which continue to show their actual settlement balance and applied percentage.
