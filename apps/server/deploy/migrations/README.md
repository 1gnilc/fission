# Platform amount migration

For databases created before the two-place Platform Amount contract, run `20260911-money-preflight.sql` first. It is read-only and returns each affected table, column, record ID and original value. Any returned record blocks migration; review the related balances, Ledger entries and payment facts together instead of independently rounding them.

For a lossless database, stop all application writers and run `20260911-money-to-cents.sql` once. The script repeats the guard, copies the old Sub-Transaction amount to provider_amount, then narrows the 23 ordinary columns and installs the successful-Collection zero-posting constraint. MySQL DDL implicitly commits, so retain the normal deployment database backup and inspect the last completed statement after a failed DDL execution. A guard rejection leaves the named procedure present; remove it before a reviewed retry.

The scripts do not change the external merchant balance precision or percentage column shapes. New installations use `deploy/sql` directly.

`MoneyMigrationIT` executes these scripts against isolated MySQL. It verifies lossless preservation, rejection before any high-precision history is changed, and the distinction between zero Collection and zero Transfer outcomes.

# Withdrawal operation evidence

Before deploying the Admin and Server changes for ADR-0041 together, run `20260913-withdrawal-operation-evidence.sql`. It permits absent recipient-change reasons and preserves existing recipient-change history. The DDL can be rerun and does not modify Withdrawal rejection or termination reasons.

Retry and manual-confirmation requests now require `expectedTransactionNo`; older clients must be upgraded with the Server. The application does not run this migration automatically.

For environments that applied the earlier acknowledgement-table implementation, deploy the updated Server instances first, then run `20260913-remove-transfer-acknowledgement.sql` so no older instance can still write to the removed table. It drops the unneeded acknowledgement table and its contents; the corrected current schema never creates that table. Manual acknowledgement no longer accepts a reason or persists a separate audit record. It still requires the expected transaction number and retains its state-transition and idempotency checks.

# Admin locale namespaces

When upgrading an existing database to the Admin module-based locale files, run `20260915-admin-locale-namespaces.sql` together with the frontend update. It replaces the stored menu titles `page.dashboard.title` and `page.auth.profile` with `dashboard.title` and `auth.profile`. Only exact old-key matches are changed; custom titles remain intact. The script is safe to repeat and is not run automatically. Fresh databases receive the new keys from `02_admin.sql`.

# Admin Market paths

Run `20260917-admin-market-paths.sql` for existing databases to rename the built-in Market directory and its Product Category and Product routes from `/market-management` to `/market`. Menu identities and role grants stay the same. The script only changes exact old paths, is safe to repeat, and is not run automatically. Fresh databases receive the new paths from `19_market.sql`.

After migration, invalidate the Admin navigation cache keys matching `sys:admin:menu-routes:*` in the application's Redis database, or allow their 30-minute TTL to expire, then reload Admin to fetch the route tree again. Update bookmarks to `/market/category` and `/market/product`; the old paths are no longer registered.
