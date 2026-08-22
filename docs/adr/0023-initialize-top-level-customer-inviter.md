---
status: accepted
---

# Initialize the top-level Customer inviter

The invitation-only Customer registration workflow requires an existing root invitation owner. Initialize exactly one top-level Customer in `apps/server/deploy/sql/08_customer.sql` with no referrer, an immutable invitation code, and an active built-in `customer` role binding. Repeated initialization restores the root Customer and its RBAC binding without creating duplicates or replacing an existing password, nickname, or avatar. All other Customer accounts remain subject to the required invitation registration workflow.
