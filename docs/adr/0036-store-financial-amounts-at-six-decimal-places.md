---
status: accepted
---

# Store financial amounts at six decimal places

Store every Platform Currency amount with a canonical six-fractional-digit fixed-point representation and enough precision to retain the former seventeen integer digits. SQL monetary columns therefore use `DECIMAL(23,6)`, Java uses exact `BigDecimal`, and TypeScript uses decimal strings backed by integer canonical units. Binary floating-point conversion is prohibited.

Frontend JSON represents Platform Currency amounts as exact decimal strings independently of storage scale. Amount response properties use `@FormatBigDecimal`: insignificant trailing zeroes are removed, at least two fractional digits remain, exponent notation is prohibited, and no rounding is permitted. Thus `100.000000`, `100.100000`, and `100.123400` are projected as `"100.00"`, `"100.10"`, and `"100.1234"`. Percentage and rate properties retain their owning output contracts, and Provider JSON remains owned by each Adapter rather than this response annotation.

Storage scale does not define business precision. Deposit requests, Deposit Amount Options, Deposit Gifts, Market amounts, and current reward outputs retain their owning two-decimal rules. Collection payments may contain up to six nonzero fractional digits. Withdrawal and Transfer independently require whole NGN amounts, including independent validation when a Transfer is constructed and when its callback is applied.

Provider Adapters own wire precision and formatting. Before signing or sending a request, an Adapter must prove that the canonical amount fits that Provider operation without rounding, then render the exact fixed or trimmed representation required by the protocol. Incoming Provider amounts are likewise validated against that protocol's maximum and normalized without monetary rounding; SHPay currently accepts up to four fractional digits for Collection callbacks.

This separation permits exact accumulation of Provider payments in Customer Balance, Paid Amount, Customer Deposit Total, and Customer Balance Ledger while retaining stricter rules in workflows that need them. A Provider amount exceeding the six-digit canonical storage scale is rejected and surfaced for operational handling rather than rounded silently.
