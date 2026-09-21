---
status: accepted
---

# Separate Payment Bank identity from Provider routing codes

A Payment Bank represents one bank identity selected by Customers and Admin Users. Its server-derived Symbol removes every ASCII space from the submitted Bank Name and applies `Locale.ROOT` uppercase; the Symbol is the unique import and merge key, while the original Bank Name remains unchanged presentation data. Bank Name updates regenerate the Symbol and must preserve Symbol uniqueness.

The existing-database migration may derive Symbols with SQL `UPPER` only for ASCII Bank Names, where it is equivalent to the runtime rule. A non-ASCII historical name requires an explicit Symbol override computed with the runtime `Locale.ROOT` algorithm; the preflight lists missing overrides and stops before persistent mutation rather than storing a dialect-dependent value.

A Provider Bank Code is routing configuration owned by the pairing of one Payment Bank and one Payment Provider. Store it in `nv_payment_provider_bank_code`, with uniqueness for both `(payment_bank_id, provider)` and `(provider, bank_code)`. Do not store one Provider-independent Bank Code on Payment Bank, infer one Provider's code from another, add Provider-specific columns to Payment Bank, or duplicate Payment Banks per Provider.

Provider Bank Code rows are Payment Bank-owned values rather than independently managed resources. Their IDs never cross the Payment Bank module interface, no API manages one row independently, and a Payment Bank transaction physically replaces removed mappings. They omit `del` because logical deletion would retain rows inside both Provider routing uniqueness constraints and prevent a removed mapping from being added again. Their creation and update timestamps remain operational persistence metadata.

Provider Bank Code mappings determine Transfer Channel compatibility. An enabled Payment Channel is compatible with a Payment Bank only when that bank has a mapping for the channel's Payment Provider. Payment Channel Priority orders the compatible channels by descending priority and then ascending Payment Channel ID. Channel Tags are removed; compatibility and ordering each have one source of truth.

A Withdrawal freezes Payment Bank identity and Bank Name but not a Provider Bank Code because no Payment Provider has been selected yet. Creating a Transfer Attempt resolves the selected Payment Channel's Payment Provider, requires the corresponding Provider Bank Code, and freezes that code in the Payment Transaction before Provider I/O. Retrying the same Transfer Attempt reuses its Payment Transaction snapshot; a later Transfer Attempt resolves the then-current mapping.

Payment Bank imports select one Payment Provider for the batch and derive each row's Symbol from its Bank Name. Equal Symbols merge into the existing Payment Bank without rewriting its Bank Name or enabled state; the import adds the missing Provider Bank Code, treats an identical mapping as unchanged, and rejects conflicting mappings atomically. Provider Code support is managed separately from Payment Bank presentation and lifecycle.

[ADR-0043](0043-preserve-bank-identity-when-provider-support-changes.md) extends this decision with non-deleting bank identities, derived availability, overwrite imports, and selection of one synchronization source per Provider at use time. The additive import semantics above remain the normal import mode.
