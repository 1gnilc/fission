# Architecture Decision Records

All repository ADRs live in this directory, including decisions scoped to one context or module. ADRs remain in the index after replacement so the reason for an earlier design is not lost.

Legacy ADRs without status frontmatter are accepted. A fully replaced ADR uses `status: superseded by ADR-NNNN`; a partially replaced ADR remains accepted and states the superseded scope in its body and in this index.

| ADR | Status |
| --- | --- |
| [0001: Use the Vben monorepo for admin and server](0001-use-vben-monorepo-for-admin-and-server.md) | Accepted |
| [0002: Serialize pagination metadata as numbers](0002-serialize-pagination-metadata-as-numbers.md) | Accepted |
| [0003: Resolve client-facing backend errors at source](0003-resolve-client-facing-backend-errors-at-source.md) | Accepted |
| [0004: Standardize application instants on UTC](0004-standardize-application-instants-on-utc.md) | Accepted |
| [0005: Explicitly compose shared infrastructure configuration](0005-explicitly-compose-shared-infrastructure-configuration.md) | Accepted |
| [0006: Restore the default admin baseline](0006-restore-default-admin-baseline.md) | Accepted |
| [0007: Separate baseline access from management roles](0007-separate-baseline-access-from-management-roles.md) | Accepted |
| [0008: Separate UI action visibility from API enforcement](0008-separate-ui-action-visibility-from-api-enforcement.md) | Accepted |
| [0009: Protect built-in RBAC resources](0009-protect-built-in-rbac-resources.md) | Accepted |
| [0010: Keep dynamic internationalization auxiliary to business resources](0010-keep-dynamic-i18n-auxiliary-to-business-resources.md) | Accepted |
| [0011: Use global Message Keys and category-scoped bundles](0011-use-global-message-keys-and-category-scoped-bundles.md) | Accepted |
| [0012: Cache Admin query results in Redis](0012-cache-admin-query-results-in-redis.md) | Accepted |
| [0013: Keep Mobile independent from Admin application infrastructure](0013-keep-mobile-independent-from-admin-application-infrastructure.md) | Accepted |
| [0014: Separate Customer and Admin identities](0014-separate-customer-and-admin-identities.md) | Accepted |
| [0015: Define Customer session access records](0015-define-customer-session-access-records.md) | Accepted; Customer identity/response contract and exactly-three public-permission count superseded by 0021; protected-access failure semantics refined by 0033 |
| [0016: Restore the default Customer baseline](0016-restore-the-default-customer-baseline.md) | Superseded by 0020 |
| [0017: Share session mechanics without sharing identity](0017-share-session-mechanics-without-sharing-identity.md) | Accepted |
| [0018: Inject request error messages at the application boundary](0018-inject-request-error-messages-at-the-application-boundary.md) | Accepted |
| [0019: Manage images by S3 object key](0019-manage-images-by-s3-object-key.md) | Accepted; editorial external-image URL exception defined by 0041 |
| [0020: Require Customer registration](0020-require-customer-registration.md) | Accepted; refined by 0023 |
| [0021: Use invited Customer Phone Identities](0021-use-invited-customer-phone-identities.md) | Accepted |
| [0022: Validate client business strings without normalization](0022-validate-client-business-strings-without-normalization.md) | Accepted |
| [0023: Initialize the top-level Customer inviter](0023-initialize-top-level-customer-inviter.md) | Accepted |
| [0024: Route Provider callbacks through Payment Transaction snapshots](0024-route-provider-callbacks-through-payment-transaction-snapshots.md) | Accepted; Transfer channel-resolution portion superseded by 0027 |
| [0025: Use a polymorphic Payment Transaction reference](0025-use-a-polymorphic-payment-transaction-reference.md) | Accepted; database `(type, ref_id)` uniqueness and Withdrawal cardinality superseded by 0027 |
| [0026: Claim Transfer Initiation before Provider I/O](0026-claim-transfer-initiation-before-provider-io.md) | Superseded by 0027 |
| [0027: Allow sequential Transfer Attempts per Withdrawal](0027-allow-sequential-transfer-attempts-per-withdrawal.md) | Accepted |
| [0028: Model append-only audit rows without update or delete fields](0028-model-append-only-audit-rows-without-update-or-delete-fields.md) | Accepted |
| [0029: Resolve the Current Announcement by scope](0029-resolve-current-announcement-by-scope.md) | Superseded by 0031 |
| [0030: Model content-owned value rows without independent lifecycle fields](0030-model-content-owned-value-rows-without-independent-lifecycle-fields.md) | Accepted |
| [0031: Present Applicable Announcements as a runtime queue](0031-present-applicable-announcements-as-a-runtime-queue.md) | Accepted |
| [0032: Keep Customer balance as a snapshot with ledger evidence](0032-keep-customer-balance-as-a-snapshot-with-ledger-evidence.md) | Accepted |
| [0033: Separate Authentication, Authorization, and Access Denied Handling](0033-separate-authentication-authorization-and-denied-handling.md) | Accepted |
| [0034: Separate Payment Bank identity from Provider routing codes](0034-separate-payment-bank-identity-from-provider-routing-codes.md) | Accepted; bank lifecycle and import modes extended by 0043 |
| [0035: Model Provider payments as Payment Sub-Transactions](0035-model-provider-payments-as-payment-sub-transactions.md) | Accepted; partially supersedes 0024 callback-processor seam and 0032 generic Ledger uniqueness |
| [0036: Store financial amounts at six decimal places](0036-store-financial-amounts-at-six-decimal-places.md) | Accepted |
| [0037: Enforce Withdrawal Eligibility at submission](0037-enforce-withdrawal-eligibility-at-submission.md) | Accepted |
| [0038: Derive Operational Statistics from Current Real Customer Classification](0038-derive-operational-statistics-from-current-real-customer-classification.md) | Accepted; invitation filtering and acquisition attribution superseded by 0042 |
| [0039: Keep Market relationships free of database foreign keys](0039-keep-market-relationships-free-of-database-foreign-keys.md) | Accepted |
| [0040: Prefer module-level Admin management roles](0040-prefer-module-level-admin-management-roles.md) | Accepted |
| [0041: Unify editorial rich text across Admin and Mobile](0041-unify-editorial-rich-text-across-admin-and-mobile.md) | Accepted |
| [0042: Separate Customer Agent Classification from statistical inclusion](0042-separate-customer-agent-classification-from-statistical-inclusion.md) | Accepted |
| [0043: Preserve Payment Bank identity when Provider support changes](0043-preserve-bank-identity-when-provider-support-changes.md) | Accepted |
| [0044: Own Payment Endpoints in Provider protocols](0044-own-payment-endpoints-in-provider-protocols.md) | Accepted |
| [0045: Publish Admin-selected Lottery results](0045-publish-admin-selected-lottery-results.md) | Accepted |
| [0046: Separate Collection and Transfer Channel Codes](0046-separate-collection-and-transfer-channel-codes.md) | Accepted |
| [0047: Identify merchant-only Payment Channels by Merchant ID](0047-identify-merchant-only-payment-channels.md) | Accepted |
| [0048: Settle Compute Wallet earnings from historical balances](0048-settle-compute-wallet-earnings-from-historical-balances.md) | Accepted |
| [0049: Apply Compute Wallet tiers to the entire settlement balance](0049-apply-compute-wallet-tiers-to-the-entire-settlement-balance.md) | Accepted; administration ownership superseded by 0050 |
| [0050: Own Compute Wallet administration in its module](0050-own-compute-wallet-administration-in-its-module.md) | Accepted |
