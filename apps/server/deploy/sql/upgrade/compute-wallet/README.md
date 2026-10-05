# Compute Wallet upgrade

For a current-schema database without Compute Wallet, run `2026-10-04-add-compute-wallet.sql` once, followed by `../../20_compute_wallet.sql` and `../../21_admin_capability_roles.sql`, before deploying the matching application. The feature resource and exact role catalog scripts own their definitions; do not replay the full empty-database sequence. Existing balances are untouched and both new amounts start at zero. Assign the new `finance:compute-wallet:view` role explicitly to operators who need it; existing financial-rule managers receive the new Setting capability.

A fresh database uses the current initialization sequence, including `20_compute_wallet.sql` before the final role catalog, and does not run the ALTER migration.
