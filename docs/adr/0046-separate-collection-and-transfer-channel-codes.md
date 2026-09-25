---
status: accepted
---

# Separate Collection and Transfer Channel Codes

A Provider may route Collection and Transfer through different codes. Payment Channel configuration therefore owns two independent fields, Collection Channel Code and Transfer Channel Code. Fixed-code Providers require both; SHPay and XingQiuPay require neither and continue using Provider App ID and their existing dynamic routing protocols. The fixed-code configuration is unique by Payment Provider plus the pair of operation codes. App-based uniqueness remains Payment Provider plus Provider App ID.

Admin may edit either code through the existing Payment Channel update capability. Payment Provider and Provider App ID remain immutable. The existing `finance:payment-channel:manage` Role owns these fields; no new API, Permission, Menu or Role is introduced.

Each new Payment Transaction freezes only the code selected for its Payment Operation in its existing Provider Channel Code field. Retries, callbacks, order queries and historical presentation use that snapshot rather than current channel configuration. Do not duplicate both configuration fields into every transaction. Merchant balance and the currently supported app-based bank queries do not consume an operation code.

Migrate each old Payment Channel code into both new configuration fields, preserving nulls, IDs, credentials, status, timestamps and every historical transaction snapshot. Remove the old configuration column and API field. Re-running the completed migration preserves subsequent edits to either new code. The application and migration must be deployed together with writes stopped; no dual-format configuration reader is retained.
