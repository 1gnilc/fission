# Platform amount migration

For databases created before the two-place Platform Amount contract, run `20260911-money-preflight.sql` first. It is read-only and returns each affected table, column, record ID and original value. Any returned record blocks migration; review the related balances, Ledger entries and payment facts together instead of independently rounding them.

For a lossless database, stop all application writers and run `20260911-money-to-cents.sql` once. The script repeats the guard, copies the old Sub-Transaction amount to provider_amount, then narrows the 23 ordinary columns and installs the successful-Collection zero-posting constraint. MySQL DDL implicitly commits, so retain the normal deployment database backup and inspect the last completed statement after a failed DDL execution. A guard rejection leaves the named procedure present; remove it before a reviewed retry.

The scripts do not change the external merchant balance precision or percentage column shapes. New installations use `deploy/sql` directly.

`MoneyMigrationIT` executes these scripts against isolated MySQL. It verifies lossless preservation, rejection before any high-precision history is changed, and the distinction between zero Collection and zero Transfer outcomes.
