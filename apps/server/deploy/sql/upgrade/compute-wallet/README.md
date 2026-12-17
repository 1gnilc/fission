# Compute Wallet upgrades

For a current-schema database without Compute Wallet, run `2026-10-04-add-compute-wallet.sql` once, followed by `../../20_compute_wallet.sql` and `../../21_admin_capability_roles.sql`, before deploying the matching application. Existing balances remain unchanged and the new wallet snapshots start at zero.

For an existing single-rate wallet, run `2026-10-05-add-earning-tiers.sql` to preserve its rate as one zero-threshold tier. Example tiers are never seeded into an existing installation; completed earnings and historical Setting Logs remain unchanged.

Run `2026-10-05-independent-module.sql` before deploying the independent administration endpoints, then replay `../../20_compute_wallet.sql` and `../../21_admin_capability_roles.sql`. The migration preserves the record role identity, transfers current financial-rule managers' wallet authority to `compute-wallet:setting:manage`, preserves Custom Role permission identities, and supplies the new Compute Wallet menu ancestor. `compute-wallet:record:view` and rule management remain separately assignable.

When deploying a version with Cash Bonus, run `../../20_cash_bonus.sql` before the final role catalog. [Cash Bonus upgrade procedure](../README.md#现金奖励活动)

After the resource initializer, run `2026-10-05-position-after-finance.sql` to place Compute Wallet immediately after the existing Finance menu, including installations with a customized Finance order. After all upgrade scripts finish, clear only the Admin role-code and navigation caches; Customer and Admin sessions remain valid.

Do not replay the full empty-database sequence over a development or production database. The feature resource initializer and exact role catalog own the current definitions; all upgrade scripts preserve financial values.
