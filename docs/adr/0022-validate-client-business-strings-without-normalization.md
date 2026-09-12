---
status: accepted
---

# Validate client business strings without normalization

Customer and Admin business strings are validated and persisted as submitted, preserving null, empty, whitespace, and case distinctions. Each field defines its permitted format; a generic trim or case-fold step would silently change identity or user data.

Numeric strings, including decimal Settings and amounts, express numbers rather than exact textual identities. Their field-specific numeric constraints permit equivalent representations such as `25.11` and `25.1100`; [ADR-0036](0036-separate-platform-amounts-from-provider-amounts.md) defines ordinary platform precision and external-amount exceptions.

Provider protocol parsing and server-derived identities such as Payment Bank Symbol belong to their own contracts. This distinction keeps exact user data intact without treating numeric formatting or external protocols as literal business text.
