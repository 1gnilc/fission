---
status: accepted
---

# Require Customer registration

Every non-root Customer identity must be created through the phone-and-invitation registration workflow so no ordinary account bypasses invitation binding, registration-gift accounting, or Customer statistics. ADR-0023 refines this decision by defining the single top-level Customer required as the invitation root; the registration requirement remains accepted for every other Customer. Retain the built-in `customer` role and its mandatory binding for every non-deleted Customer, including a Customer whose account status is disabled.
