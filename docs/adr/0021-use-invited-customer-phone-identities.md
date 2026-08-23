---
status: accepted
---

# Use invited Customer Phone Identities

Identify a Customer by the unique pairing of Country Calling Code and a digits-only local phone submitted in its exact form. Do not trim surrounding whitespace or infer or validate a national numbering plan from the calling code. Customer registration requires an enabled inviter's immutable six-digit Invitation Code, creates the Customer and mandatory `customer` role binding atomically, and derives at most three Team Customer membership levels from the immutable direct inviter chain. Do not retain a Customer username or a concatenated full-phone identity. ADR 0022 defines the shared exact-string validation contract.

Database unique constraints remain authoritative for Customer phone and Invitation Code uniqueness. Customer persistence generates an Invitation Code for each save attempt and retries at most five times before failing the registration transaction; it does not lock candidate Phone Identities or Invitation Codes before insertion.

Expose registration, login, refresh, and logout as public Customer session operations. Registration returns no Session; Mobile establishes one through the standard login operation after registration commits. Customer information returns the separate calling code and national phone together with Customer Profile and Invitation Code, without credentials, role bindings, or internal access state. This decision supersedes ADR-0015's complete Customer-information response field list and username-based Customer API contract; ordinary Customer registration remains invitation-only, with the single top-level invitation root defined by ADR-0023.
