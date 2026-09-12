# Admin Role Catalog

This reference explains the existing role design. [ADR-0040](../adr/0040-prefer-module-level-admin-management-roles.md) records its trade-off.

The [catalog initializer](../../apps/server/deploy/sql/21_admin_capability_roles.sql) owns exact built-in grants; the [expected-catalog fixture](../../apps/server/fission-core/src/test/resources/sql/fixture/admin_capability_role_expected_catalog.txt) verifies them. These files contain the current catalog, avoiding a second copy here.

## Access Model

- Every Admin User has the `admin` baseline for shell and self-service access. Independently assignable Management Roles supply business access; effective access is the Permission/Menu union.
- A built-in Management Role normally covers a complete module. Confirmed separation of duties explains existing splits such as Withdrawal review and execution. Environment-specific combinations use Custom Roles.
- Each Management Role includes the navigation and bounded read dependencies needed to use it with the baseline. Cross-module reads do not grant management of the provider module.
- Grants are exact allowlists. URL prefixes and adjacent pages do not automatically grant new access.
- A shared update API grants its complete operation; a hidden button cannot narrow the backend permission.
- Fresh installation assigns the Default Admin all built-in Admin Management Roles once. Later initialization preserves operator changes to assignments; see [ADR-0007](../adr/0007-separate-baseline-access-from-management-roles.md).
- Role names describe capabilities. The project uses `view`, `manage`, `process`, `review`, and `execute` in new codes and retains established `manager`/`viewer` codes.

## Cross-Module Examples

Withdrawal execution reads Payment Bank options without receiving Payment Bank management. Deposit processing reads Payment Channel options without receiving Payment Channel management. Product management reads Product Category options without receiving Product Category management.

Role changes affect both API enforcement and UI access. The catalog and fixture expose the exact targets to review; the appropriate implementation and validation depend on the requested change.

The migration-created Custom Role `setting:referral-level:manage` is operator-owned and absent from repeatable built-in initialization.
