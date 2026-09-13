# Architecture Decision Records

These records explain significant project choices and their trade-offs. Consult the relevant topic; reconsider a decision when current requirements or evidence justify it. Implementation details remain in code and operational guides.

Records below are current accepted decisions, including older files without status frontmatter. Their bodies describe the surviving decision when a later ADR replaced part of the original design.

## Current Decisions

### Workspace And Shared Infrastructure

- [0001: Use the Vben monorepo for admin and server](0001-use-vben-monorepo-for-admin-and-server.md)
- [0002: Serialize pagination metadata as numbers](0002-serialize-pagination-metadata-as-numbers.md)
- [0003: Resolve client-facing backend errors at source](0003-resolve-client-facing-backend-errors-at-source.md)
- [0004: Standardize application instants on UTC](0004-standardize-application-instants-on-utc.md)
- [0005: Explicitly compose shared infrastructure configuration](0005-explicitly-compose-shared-infrastructure-configuration.md)
- [0012: Cache Admin query results in Redis](0012-cache-admin-query-results-in-redis.md)
- [0013: Keep Mobile independent from Admin application infrastructure](0013-keep-mobile-independent-from-admin-application-infrastructure.md)
- [0018: Inject request error messages at the application boundary](0018-inject-request-error-messages-at-the-application-boundary.md)
- [0019: Manage images by S3 object key](0019-manage-images-by-s3-object-key.md)
- [0022: Validate client business strings without normalization](0022-validate-client-business-strings-without-normalization.md)

### Identity And Access

- [0006: Restore the default admin baseline](0006-restore-default-admin-baseline.md)
- [0007: Separate baseline access from management roles](0007-separate-baseline-access-from-management-roles.md)
- [0008: Separate UI action visibility from API enforcement](0008-separate-ui-action-visibility-from-api-enforcement.md)
- [0009: Protect built-in RBAC resources](0009-protect-built-in-rbac-resources.md)
- [0014: Separate Customer and Admin identities](0014-separate-customer-and-admin-identities.md)
- [0015: Define Customer session access records](0015-define-customer-session-access-records.md)
- [0017: Share session mechanics without sharing identity](0017-share-session-mechanics-without-sharing-identity.md)
- [0020: Require Customer registration](0020-require-customer-registration.md)
- [0021: Use invited Customer Phone Identities](0021-use-invited-customer-phone-identities.md)
- [0023: Initialize the top-level Customer inviter](0023-initialize-top-level-customer-inviter.md)
- [0033: Separate Authentication, Authorization, and Access Denied Handling](0033-separate-authentication-authorization-and-denied-handling.md)
- [0040: Prefer module-level Admin management roles](0040-prefer-module-level-admin-management-roles.md)
- [0041: Bind Admin Transfer commands to the observed Attempt](0041-bind-admin-transfer-commands-to-the-observed-attempt.md)

### Content And Persistent Values

- [0010: Keep dynamic internationalization auxiliary to business resources](0010-keep-dynamic-i18n-auxiliary-to-business-resources.md)
- [0011: Use global Message Keys and category-scoped bundles](0011-use-global-message-keys-and-category-scoped-bundles.md)
- [0028: Model append-only audit rows without update or delete fields](0028-model-append-only-audit-rows-without-update-or-delete-fields.md)
- [0030: Model content-owned value rows without independent lifecycle fields](0030-model-content-owned-value-rows-without-independent-lifecycle-fields.md)
- [0031: Present Applicable Announcements as a runtime queue](0031-present-applicable-announcements-as-a-runtime-queue.md)

### Finance And Market

- [0024: Route Provider callbacks through Payment Transaction snapshots](0024-route-provider-callbacks-through-payment-transaction-snapshots.md)
- [0025: Use a polymorphic Payment Transaction reference](0025-use-a-polymorphic-payment-transaction-reference.md)
- [0027: Allow sequential Transfer Attempts per Withdrawal](0027-allow-sequential-transfer-attempts-per-withdrawal.md)
- [0032: Keep Customer balance as a snapshot with ledger evidence](0032-keep-customer-balance-as-a-snapshot-with-ledger-evidence.md)
- [0034: Separate Payment Bank identity from Provider routing codes](0034-separate-payment-bank-identity-from-provider-routing-codes.md)
- [0035: Model Provider payments as Payment Sub-Transactions](0035-model-provider-payments-as-payment-sub-transactions.md)
- [0036: Separate platform amounts from original Provider amounts](0036-separate-platform-amounts-from-provider-amounts.md)
- [0037: Enforce Withdrawal Eligibility at submission](0037-enforce-withdrawal-eligibility-at-submission.md)
- [0039: Keep Market relationships free of database foreign keys](0039-keep-market-relationships-free-of-database-foreign-keys.md)

### Statistics

- [0038: Derive Operational Statistics from Current Real Customer Classification](0038-derive-operational-statistics-from-current-real-customer-classification.md)

## Superseded History

These records explain replaced designs and are not current implementation instructions.

| Historical decision | Current replacement |
| --- | --- |
| [0016: Restore the default Customer baseline](0016-restore-the-default-customer-baseline.md) | [0020: Require Customer registration](0020-require-customer-registration.md); invitation root refined by [0023: Initialize the top-level Customer inviter](0023-initialize-top-level-customer-inviter.md) |
| [0026: Claim Transfer Initiation before Provider I/O](0026-claim-transfer-initiation-before-provider-io.md) | [0027: Allow sequential Transfer Attempts per Withdrawal](0027-allow-sequential-transfer-attempts-per-withdrawal.md) |
| [0029: Resolve the Current Announcement by scope](0029-resolve-current-announcement-by-scope.md) | [0031: Present Applicable Announcements as a runtime queue](0031-present-applicable-announcements-as-a-runtime-queue.md) |
