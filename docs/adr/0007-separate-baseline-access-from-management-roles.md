# Separate baseline access from management roles

Every Admin User retains the built-in `admin` role for self-service and administration-shell access, while independently assignable Management Roles grant bounded capabilities. A Management Role describes what its holders may do rather than a job, person, or primary user type; Admin Users and Management Roles remain many-to-many, and effective access is their existing Permission/Menu union.

Current-schema initialization defines and exactly maintains the built-in capability catalog but does not calculate, prune, or restore ordinary Admin User assignments. Existing database migration maps every holder from a legacy Role code to explicit capability Role codes without inspecting usernames. Empty-database provisioning uses a separate one-time bootstrap to grant `rbac:manager` to the Default Admin; repeated initialization restores only the mandatory `admin` binding.

Ordinary Admin Users do not inherit management merely by signing in, and every role replacement or unbind entry point rejects removal of the `admin` binding instead of silently restoring it. Custom Roles and their assignments remain operator-owned.
