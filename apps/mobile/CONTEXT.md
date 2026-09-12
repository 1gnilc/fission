# Customer Platform

The Customer Platform covers identity, content, finance, earning products, and referrals across Mobile, Server, and Admin. Customer and Admin accounts have independent sessions.

## Identity

**Customer**: A person using the Customer Platform, with the mandatory `customer` access role and no implicit administrator privileges.

**Customer Phone Identity**: The unique pair of Country Calling Code and national phone number used for registration and login, with no separate username. Invitation-based creation is described in [ADR-0021](../../docs/adr/0021-use-invited-customer-phone-identities.md).

**Customer Session**: One authenticated Customer login, independently refreshable and revocable; one Customer may have multiple sessions.

**Customer Online Presence**: Customer-level activity within the previous fifteen minutes, shared across sessions.

**Customer Activity Hour**: A durable Customer/UTC-hour activity fact used for historical statistics, distinct from current presence.

**Customer Profile**: The Customer-maintained nickname, avatar, and optional email, separate from identity, referral, credentials, and finance data.

**Customer Password Rule**: The login-password contract: 8–64 characters, at least three of uppercase, lowercase, digit, and special-character categories, with no whitespace. Password changes retain existing sessions.

**Customer Payment Password**: A shared six-digit credential for protected finance operations, with a shared five-failure/thirty-minute lock. Initial setup establishes it; later changes verify the old value, while an Admin reset returns it to unset.

**Customer Account Status**: Enabled or disabled access; disablement revokes sessions and blocks Customer-initiated operations while retaining financial records, Provider processing, and passive referral effects.

**Real Customer Classification**: An operator-managed statistics classification, independent of access and financial eligibility. Its current value can exclude or restore historical statistical contribution without altering business records.

## Editorial Content

**Banner**: An enabled carousel item with a Managed Image and explicit display order.

**News**: A localized article with a cover image, publication time, and view count; Mobile exposes enabled articles.

**About Us Content**: The optional singleton localized rich-text body, edited in place rather than published as separate versions.

**Content Variant**: One locale's editorial content; English is required, with optional Hausa and Yoruba falling back to English.

**Announcement**: A localized message enabled for all Customers or explicit recipients, without scheduled start or expiry.

**Announcement Scope**: All Customers or a specific recipient set; the scope changes while disabled, while a targeted recipient set can be edited immediately.

**Targeted Announcement**: An Announcement for 1–1,000 explicit Customers, independent of their enabled status; overlapping recipient sets and multiple enabled announcements are supported.

**Announcement Publication Time**: Its latest enablement time, distinct from creation or editing time.

**Applicable Announcement**: An enabled message eligible for the current visitor; anonymous visitors receive all-Customer messages, while signed-in Customers also receive matching targeted messages.

**Announcement Presentation Queue**: The ordered applicable messages loaded for one Mobile runtime, with confirm and close sharing the same temporary acknowledgement. [ADR-0031](../../docs/adr/0031-present-applicable-announcements-as-a-runtime-queue.md) explains why this replaced single-message resolution.

## Money And Deposits

**Platform Currency**: Nigerian naira (`NGN`), independent of a Customer's calling code.

**Platform Amount**: A platform balance or financial-record amount expressed in cents; Withdrawal and Transfer additionally require whole NGN. Precision and original Provider amounts are separated by [ADR-0036](../../docs/adr/0036-separate-platform-amounts-from-provider-amounts.md).

**Customer Balance**: The authoritative available balance snapshot, accompanied by immutable Customer Balance Ledger evidence; it is not derived by replaying the Ledger.

**Deposit**: The Customer's request to add funds (“充值”), fulfilled by Provider-facing Collection.

**Collection**: The external operation that receives funds for a Deposit; initiation and the Customer's return from checkout do not establish successful payment.

**Collected Amount**: The exact amount reported for one successful Provider payment, also called Provider Amount in the payment record.

**Collection Posting Amount**: That payment's platform amount after independent two-place `HALF_UP` rounding, distinct from the original Collected Amount.

**Deposit Amount Option**: A selectable Deposit amount and associated gift, snapshotted when the Deposit is created.

**Deposit Principal**: The selected target amount, used as the gift threshold rather than a cap on received funds.

**Paid Amount**: The cumulative Collection Posting Amounts for a Deposit, excluding Gift.

**Deposit Gift**: Platform-funded credit applied once when Paid Amount first reaches the Deposit Principal.

**Deposit Credit**: Paid Amount plus an earned Deposit Gift.

**Customer Deposit Total**: The Customer's cumulative successful posting amounts, excluding gifts and referral rewards.

**Ever-Deposited Customer**: A Customer with at least one paid Deposit, even when its positive Provider payment rounds to zero; it is distinct from direct-referral qualification.

**Registration Gift**: The one-time configured balance credit belonging to successful Customer registration.

**Deposit Continuation**: Reopening a pending Deposit's existing Checkout URL without initiating another payment.

## Payments And Banks

**Payment Provider**: The protocol integration, currently NekPay, WatchPay, Suppay, or SHPay.

**Payment Channel**: A merchant integration with a Provider, disabled rather than deleted; current credentials and endpoints affect new transactions.

**Payment Channel Snapshot**: The immutable channel identity and execution configuration retained by a Payment Transaction, insulating in-flight work from later channel edits.

**Payment Channel Priority**: The current channel ordering, with higher values first and channel ID breaking ties; it is not a historical snapshot value.

**Provider Channel Code**: A Provider-qualified channel identity, separate from bank routing codes; SHPay uses Provider App ID instead.

**Merchant ID**: The Provider-assigned merchant identity, abbreviated `Mch` in existing technical names.

**Payment Channel Query Capability**: An optional order or merchant-balance query with its own endpoint and secret, using current query configuration rather than the execution snapshot.

**Payment Transaction**: A Deposit's Collection or one Withdrawal Transfer Attempt; it is separate from the owning business record.

**Payment Operation**: The Provider-facing `COLLECTION` or `TRANSFER`, distinct from the owning resource's `DEPOSIT` or `WITHDRAWAL` type.

**Payment Transaction Number**: Fission's immutable merchant reference, reused for retries of that transaction.

**Provider Transaction Number**: The Provider's reference for the parent transaction.

**Payment Sub-Transaction**: An immutable verified payment result under a transaction, reused by duplicate deliveries. [ADR-0035](../../docs/adr/0035-model-provider-payments-as-payment-sub-transactions.md) defines identity and application semantics.

**Payment Number**: The Provider's payment-level identity, which can differ from its parent transaction number.

**Collection Payment Type**: `INITIAL` completes the parent transaction and marks the Deposit paid; `REPEAT` adds another payment without changing those parent states.

**Provider Callback Delivery**: One asynchronous Provider notification, independently logged even when repeated or non-actionable.

**Callback Acknowledgement**: The Provider-protocol response to a delivery, distinct from the diagnostic processing result and business payment outcome.

**Collection Redirect URL**: The Customer browser's destination after checkout, distinct from a backend callback URL.

**Payment Bank**: A bank identity shared across Providers; disabling it prevents new bindings and Withdrawals without changing existing snapshots.

**Payment Bank Symbol**: The server-derived bank merge identity, distinct from its display name and Provider routing codes.

**Provider Bank Code**: A routing code qualified by both Payment Bank and Provider, frozen when a Transfer Attempt selects its channel. [ADR-0034](../../docs/adr/0034-separate-payment-bank-identity-from-provider-routing-codes.md) explains compatibility and import behavior.

## Withdrawals

**Withdrawal**: A Customer's whole-NGN request to withdraw funds (“提现”), held and reviewed before a Provider Transfer.

**Withdrawal Eligibility**: A permanent qualification gained by purchasing an Earning Product, unaffected by order expiry; [ADR-0037](../../docs/adr/0037-enforce-withdrawal-eligibility-at-submission.md) explains submission-time enforcement.

**Withdrawal Status**: The business request's review, execution, or final state, distinct from a Provider transaction's state. [ADR-0027](../../docs/adr/0027-allow-sequential-transfer-attempts-per-withdrawal.md) describes attempts and retry transitions.

**Transfer**: The external operation that sends the Withdrawal's net amount to its recipient; acknowledgement of initiation does not establish payment.

**Transfer Attempt**: One execution with its own transaction number and immutable snapshot; a Withdrawal can have sequential attempts but at most one active attempt.

**Withdrawal Account**: The Customer's single optional saved bank account, bound once by the Customer with payment-password verification and replaceable by Admin; it has no delete/unbind workflow.

**Bank Account Identity**: The globally unique pair of Payment Bank and Account Number; identical account numbers at different banks remain different identities.

**Withdrawal Transfer Recipient**: The bank and account details retained for one Withdrawal, separate from the saved Withdrawal Account and audited independently when Admin changes them.

**Withdrawal Amount Option**: A predefined amount selectable within the configured Withdrawal range.

**Withdrawal Fee**: The requested amount's percentage fee, rounded `HALF_UP` to whole NGN and fixed at submission.

**Transfer Amount**: The requested Withdrawal amount minus its fixed fee.

**Withdrawal Submission Window**: An optional weekly schedule evaluated in its own configured time zone, independent of the Work Schedule; clearing it removes the restriction.

**Withdrawal Hold**: The full requested amount removed from available balance at submission.

**Withdrawal Release**: One-time restoration of held funds after rejection or final Transfer failure.

**Customer Withdrawal Total**: The cumulative requested amount of paid Withdrawals, excluding rejected or failed requests.

## Market

**Earning Product**: A purchasable offering with a category, level, principal amount, duration, and Daily Earning Rate; Product Level is distinct from Referral Level.

**Customer Earning Product Order**: A time-bounded purchase whose principal remains committed; only generated Earning Balance can be transferred out.

**Daily Earning Rate**: The percentage of an order's principal earned for one Work Date, with a `0.01` NGN minimum earning.

**Customer Daily Earning Rate Override**: An optional Admin-assigned rate of `0.01%`–`100.00%` at two-place precision, applied to future earning calculations including existing orders. Null restores each product's rate without rewriting previous earnings.

**Earning Balance**: An order's accumulated earnings not yet transferred to Customer Balance, excluding principal.

**Purchase**: Payment from Customer Balance for an order, protected by the shared payment password and permanently granting Withdrawal Eligibility.

**Product Earnings Transfer**: A payment-password-protected move of positive Earning Balance into Customer Balance with matching evidence in both ledgers.

**Complete Work**: Claiming an in-progress order's earning once per permitted Work Date.

**Work Date**: A calendar date in the configured Work Schedule time zone, rather than a rolling 24-hour period. A claim requires a date later than the order's previous claim, including after time-zone changes.

**Work Schedule**: The global allowed weekdays for Complete Work, defaulting to Monday–Saturday in `Africa/Lagos`; an empty set pauses work. Disallowed dates still consume the order's duration and provide no catch-up earning.

**Used Product**: A product with at least one successful order; it cannot be deleted, and its duration, amount, and earning rate are immutable. Name, image, and enabled state remain editable.

**Customer Earning Product Ledger Entry**: Immutable order evidence for principal transfer-in, earning, or earnings transfer-out, distinct from the Customer Balance Ledger.

## Referrals And Ledger

**Invitation Code**: A Customer's immutable, unique six-digit registration code, with significant leading zeroes and `000000` excluded.

**Referrer**: The immutable direct inviter from whom the L1–L3 Referral Relationships are derived.

**Team Customer**: A referred Customer viewed from one ancestor and referral level; a Customer Team is the collection across the three levels.

**Qualified Direct Referral**: A direct referral whose first successful payment applied qualification once for its Referrer, distinct from a statistics classification.

**Referral Tier**: Regular, gold, platinum, or diamond, determining the direct-referral reward rate; regular is the implicit zero-rate default.

**Referral Tier Progression**: Advancement based on Qualified Direct Referrals; a manual tier change disables automatic progression. Re-enabling catches up without downgrading, after which each new qualification advances at most one tier.

**Referral Level Reward**: Independently calculated rewards to L1, L2, and L3 referrers, based on the payment's posting amount and configured rates.

**Referral Tier Reward**: An additional posting-amount-based reward to the direct Referrer using the current tier, after that payment's qualification and progression.

**Platform-Funded Referral Reward**: Additional platform credit that never reduces the depositor's principal or Gift and is not gated by a separate platform balance.

**Customer Balance Ledger**: Immutable evidence of available-balance movements, maintained atomically with the authoritative snapshot; see [ADR-0032](../../docs/adr/0032-keep-customer-balance-as-a-snapshot-with-ledger-evidence.md).

**Ledger Reference**: The owning business record, such as Deposit or Withdrawal, rather than the payment transaction number; workflow identity prevents duplicate effects.
