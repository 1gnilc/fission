---
status: accepted
---

# Define Customer session access records

Every non-deleted Customer has the mandatory built-in `customer` role, including disabled accounts. Initialization restores missing baseline bindings; role replacement and unbinding reject removal of the baseline.

Registration, login, refresh, and logout are public session operations. Access tokens use the Authorization Bearer header; refresh tokens use `X-Refresh-Token`. Customer information is protected by the Customer role, without introducing Customer navigation menus.

The shared role-assignment boundary applies account-specific baseline policies. This keeps mandatory access consistent across assignment entry points while preserving independent Customer and Admin sessions.

The former username login and fixed public-permission count were replaced by [ADR-0021](0021-use-invited-customer-phone-identities.md). [ADR-0033](0033-separate-authentication-authorization-and-denied-handling.md) defines the distinction between authentication failure and anonymous access denial.
