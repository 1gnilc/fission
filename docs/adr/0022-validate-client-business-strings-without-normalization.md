---
status: accepted
---

# Validate client business strings without normalization

Validate business strings received through Customer and Admin APIs exactly as submitted. The backend does not trim, case-fold, reformat, or otherwise replace a submitted business string before validation or persistence. Each field validates the characters, length, and complete format it owns. A space is treated like any other character: when it is outside that field's permitted format it fails for the same reason as any other disallowed character, not through a separate whitespace-normalization rule.

Decimal Setting inputs and monetary amount strings are explicit exceptions. Validate them by effective numeric precision: the value must be representable with at most two decimal places after trailing zeros are ignored. Store accepted values in the canonical two-decimal representation owned by the Setting or finance boundary. For example, `25`, `25.1`, `25.11`, and `25.110000` are accepted and stored as `25.00`, `25.10`, `25.11`, and `25.11` respectively; `25.11100` is rejected.

Keep `null`, an empty string, and a whitespace-only string as distinct inputs. Use `null` only for an operation whose contract explicitly allows omission or clearing. Do not use equality with a trimmed or stripped copy as the field's format definition. Except for Decimal Settings and monetary amount strings, persist every accepted client business string unchanged. Frontends may prepare values before submission, but backend correctness and validation do not depend on that preparation.

This decision overrides backend coding standard `VAL-006` for client business strings in these application contexts. It does not prohibit protocol parsing, server-generated canonical values, or normalization of external infrastructure metadata at the boundary that owns those values.
