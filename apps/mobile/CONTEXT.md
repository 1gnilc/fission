# Customer Platform

The Customer Platform defines the Customer-facing business model delivered through the Mobile Application and operated in part through the Admin System. Customer identity and sessions remain independent from Admin identity and sessions.

## Identity

**Customer**: A person identity that uses the Customer Platform through the Mobile Application. It is distinct from an Admin User and does not inherit administrator roles, navigation, or session contracts. _Avoid_: Mobile User, Admin User, End User, App User

**Customer Session**: The authenticated login state of a Customer. It is independent of an Admin Session and can be refreshed or revoked without changing the Customer identity.

**Customer Online Presence**: The Customer-level indication that a Customer Session accessed current Customer information within the previous 15 minutes, shared by all Customer Sessions. Qualifying activity renews it, while ending one Session does not clear presence created by another Session.

**Client IP**: The network address attributed to a Customer request for presence, registration, and audit. It may be a valid forwarded address, the direct peer address, or unknown when neither is available. _Avoid_: Proxy IP

**Allowed Weekdays**: The Admin-selected set of weekdays, in the owning schedule's configured Time Zone, on which a weekly business schedule permits its operation. It is an arbitrary set rather than a start-to-end weekday range; Withdrawal submission and Complete Work use separate Allowed Weekdays configurations. _Avoid_: Weekday Range, Start Weekday, End Weekday

**Customer Access Baseline Role**: The mandatory built-in `customer` role retained by every active Customer. _Avoid_: Customer Admin Role, Mobile User Role

**Country Calling Code**: The international telephone prefix that qualifies a Customer's national phone number. Customer registration and login submit only the string codes `"1"` and `"234"`; interface language is independent of this value. _Avoid_: Area Code, Registration Market, Language Code

**Customer Phone Identity**: The unique pairing of Country Calling Code and national phone number used for registration and login. A Customer has no separate username or concatenated full-phone identity. _Avoid_: Username, Full Phone String

**Phone Validation**: Backend validation that `dialCode` and `phone` contain only the permitted digits and lengths, without trimming or inferring a national numbering plan. Mobile limits selection to supported dialing codes but does not own the final validity decision.

**Customer Password Rule**: A Customer password is 8-64 characters, contains at least three of uppercase letters, lowercase letters, digits, and special characters, and contains no whitespace. The rule applies at registration and every password change; changing it keeps existing Customer Sessions.

**Customer Payment Password**: One nullable six-digit ASCII credential owned by a Customer and shared by every protected finance operation; initial setup requires a new value, while later changes require the current value. Five consecutive failures lock it for 30 minutes, while successful verification or an Admin reset clears the shared failure state and an Admin reset returns it to unset. _Avoid_: Withdrawal Account Payment Password, Withdrawal PIN

**Customer Profile**: The Customer-maintained `nickname`, `avatar`, and optional `email`. It excludes Customer Phone Identity, Invitation Code, Referral Relationships, Referral Tier, Customer Account Status, financial values, and login password.

**Customer Account Status**: The enabled or disabled access state of a Customer, distinct from any financial restriction. Disabled status revokes Customer Sessions and blocks Customer-initiated access while preserving identity, financial records, Referral Relationships, passive rewards, qualification counting, and tier progression; re-enabling requires a new login. _Avoid_: Reward Status, Financial Freeze

## Editorial Content

**Banner**: An Admin-managed Managed Image presented in the Mobile carousel while enabled. Its ordering is explicit and independent of creation time.

**News**: A localized editorial article with a cover image, publication time, and view count. Mobile exposes only enabled News resources.

**Customer Support Settings**: The Admin-managed support hours, direct Telegram support link, and broadcast Telegram channel link presented by Mobile. The support contact and broadcast channel are distinct destinations.

**About Us Content**: The optional singleton localized rich-text body maintained by Admin and presented by Mobile. Admin updates it in place without create, delete, enable, disable, or version lifecycles. _Avoid_: About Us Setting, About Us Publication

**Editorial Content Locale**: One of the three locales available for Admin-authored business content: `en-US`, `ha-NG`, or `yo-NG`.

**Content Variant**: The version of an editorial content resource authored for one Editorial Content Locale. The English variant is required; Hausa and Yoruba variants are optional and fall back to English when absent.

**Announcement**: A localized editorial message that can be enabled for all Customers or an explicit recipient set. Announcements have no scheduled start or expiry.

**Announcement Scope**: The applicability rule of an Announcement: `ALL_CUSTOMERS` or `SPECIFIC_CUSTOMERS`. It may change only while the Announcement is disabled; selecting all Customers clears explicit recipients, while selecting specific Customers requires a non-empty recipient set. _Avoid_: Announcement Audience, User Type, Announcement Type

**Announcement Enablement**: The manually controlled state that determines whether an Announcement is eligible for presentation; any number of Announcements in either scope may be enabled concurrently, and Announcements have no scheduled start or expiry.

**All-Customer Announcement**: An Announcement addressed to every Customer. Multiple All-Customer Announcements may be enabled concurrently.

**Targeted Announcement**: An Announcement addressed to an explicit, immediately mutable set of 1 through 1,000 Customers. Multiple Targeted Announcements may be enabled concurrently, their recipient sets may overlap, and every matching Announcement is independently applicable to a Customer. _Avoid_: User Announcement, Personal Announcement

**Announcement Recipient**: A Customer explicitly included in a Targeted Announcement. Recipient membership is independent of Customer Account Status; disabling a Customer preserves the membership but prevents access until the Customer is re-enabled and signs in.

**Announcement Publication Time**: The most recent UTC instant at which an Announcement changed from disabled to enabled. It determines presentation order, remains present when the Announcement is disabled, and is `null` only before the first known publication; re-enabling refreshes it, while content editing does not. _Avoid_: Announcement Create Time, Announcement Update Time

**Applicable Announcement**: An enabled Announcement eligible for one Mobile access. An authenticated Customer receives every Targeted Announcement for which they are a recipient plus every All-Customer Announcement, while anonymous access receives only All-Customer Announcements; Server resolution never accepts a Customer identifier from Mobile. _Avoid_: Current Announcement

**Announcement Presentation Queue**: The fixed collection returned by one Server load and presented one item at a time, ordered by Targeted before All-Customer, then later Announcement Publication Time, then larger Announcement ID. Acknowledgement advances locally until exhaustion, and later Server changes apply only to a subsequent load.

**Announcement Acknowledgement**: The single Customer-facing outcome shared by confirming or closing an Announcement. It is identified by Announcement ID and exists only for the current Mobile application runtime; the two controls do not create distinct business states, and the outcome is not a persistent or identity-scoped receipt. _Avoid_: Announcement Read Receipt, Announcement Close Result, Announcement Confirm Result

## Finance

### Money And Deposits

**Platform Currency**: The single currency used for all Customer balances and financial records. The current Platform Currency is Nigerian naira (`NGN`) for every Customer, independent of Country Calling Code.

**Financial Amount Rule**: Platform Currency amounts use fixed-point values, never binary floating-point values. Most finance boundaries use two fractional digits and `HALF_UP` for calculations; Withdrawals deliberately use whole NGN amounts and whole-unit fee rounding.

**Deposit**: A Customer's request to add funds, including its pending, paid, or cancelled lifecycle, funded by a successful Collection. The Chinese product label remains “充值”. _Avoid_: Recharge, Top Up, Collection

**Collection**: The Provider-facing operation that receives external funds for a Deposit through a Payment Channel and is carried by a Payment Transaction. It is distinct from the Deposit business record. _Avoid_: Deposit, Provider Payment, Pay-in

**Collection Initiation**: Submission of a new Collection request to the Provider. It does not mean that external funds have been received. _Avoid_: Collect, Pay, Create Payment

**Collection Initiation Result**: The synchronous, validated creation result containing Checkout URL and Provider Transaction Number. It exists only when the Provider confirms that the Collection order was created; failed or uncertain initiation closes the local transaction, while a late verified success callback may still complete it. _Avoid_: Collection Status, Collection Success, Payment Result

**Collection Description**: The deterministic Provider-facing value `Deposit {transactionNo}` generated by the Deposit boundary. It does not imply that a Deposit represents a product. _Avoid_: Goods Name, Product Name, Subject, Customer Input

**Collection Amount**: The amount requested from the Customer by Collection Initiation. It equals Deposit Principal and excludes Deposit Gift and Deposit Credit.

**Collected Amount**: The amount that a Collection Callback reports the Provider actually received. It is distinct from the Collection Amount originally requested. _Avoid_: Actual Amount, Paid Amount

**Collection Outcome**: The Provider-reported business result of a Collection; current NekPay and WatchPay callbacks support only `SUCCEEDED`, so no unobserved failure value is predeclared. It is distinct from Novum's Callback Processing Result and Payment Transaction Status.

**Checkout URL**: The Provider URL returned by Collection Initiation and opened by the Customer to complete payment. It is distinct from the Collection Redirect URL. _Avoid_: Pay URL, Payment URL, Redirect URL

**Deposit Continuation**: Reopening the existing Checkout URL of a pending Deposit whose Collection remains in progress. It does not create a new Deposit, Payment Transaction, or Collection Initiation.

### Payment Channels And Transactions

**Payment Channel**: An enabled-or-disabled Payment Provider merchant integration for Collection and Transfer, identified by immutable Payment Provider and Provider Channel Code and disabled rather than deleted. Mutable credentials, endpoints, and title affect only new Payment Transactions; initiated operations continue from their Payment Channel Snapshots. _Avoid_: Deposit Channel

**Payment Channel Title**: The single human-readable name of a Payment Channel used by both Customer and Admin views. A Payment Channel has no separate internal name. _Avoid_: Display Name, Internal Name, Channel Name

**Payment Provider**: The stable protocol identity that selects the deployed Payment Channel Strategy and qualifies Provider Channel Codes. The supported values are `nekpay` and `watchpay`, displayed as NekPay and WatchPay. _Avoid_: Payment Channel Type, Channel Type, Provider Display Name

**Provider Channel Code**: The code assigned by a Payment Provider to a Payment Channel. Together with Payment Provider it identifies a Payment Channel and does not belong to a Payment Bank. _Avoid_: Provider Code, Payment Channel Code, Channel Code

**Bank Code**: The bank-routing code selected from a Payment Bank, copied into a Withdrawal Transfer Recipient, and submitted from that immutable recipient snapshot for a Transfer. It is distinct from Provider Channel Code; the current model does not map one bank to a different code per Payment Provider.

**Bank Name**: The human-readable bank name of a Payment Bank. A Payment Transaction or Withdrawal snapshot qualifies it as `bankName` to distinguish it from other names.

**Merchant ID**: The Provider-assigned merchant identity shared by a Payment Channel's Collection and Transfer operations. _Avoid_: Merchant Account, Merchant Code

**Collection Endpoint**: The Provider API address to which a Payment Channel submits Collection requests. _Avoid_: Collection Gateway, Deposit Gateway

**Collection Secret**: The Payment Channel credential used only to sign and verify Collection protocol messages. _Avoid_: Collection Key, Deposit Secret

**Transfer Endpoint**: The Provider API address to which a Payment Channel submits Transfer requests. _Avoid_: Transfer Gateway, Payout Gateway

**Transfer Secret**: The Payment Channel credential used only to sign and verify Transfer protocol messages. _Avoid_: Transfer Key, Payout Secret

**Payment Channel Snapshot**: The immutable Payment Channel display and operation-specific execution configuration copied into a Payment Transaction at creation. Collection, Transfer, their callbacks, and history use this snapshot rather than later channel state. _Avoid_: Deposit Channel Snapshot, Operation Endpoint, Operation Secret

**Deposit Amount Option**: A predefined amount a Customer must select when initiating a Deposit, with its associated gift amount. The selected amount and gift are snapshotted into the Deposit and do not change with later option administration.

**Deposit Principal**: The amount the Customer successfully pays through the Payment Channel. It is the base for Referral Level Rewards and Referral Tier Rewards and excludes any Deposit Gift.

**Deposit Credit**: The total amount added to the Customer's balance for a paid Deposit, consisting of the Deposit Principal plus any applicable Deposit Gift.

**Customer Deposit Total**: The cumulative Deposit Principal of a Customer's paid Deposits. It excludes Deposit Gift, Registration Gift, Referral Rewards, and every other balance movement.

**Customer Withdrawal Total**: The cumulative requested amount of a Customer's paid Withdrawals. It excludes rejected or transfer-failed Withdrawals and never decreases while paid Withdrawals remain final.

**Registration Gift**: A one-time income credited to a newly registered Customer from the configured Setting. It is recorded as its own ledger type and exists only when the registration transaction commits.

**Payment Transaction**: The shared Provider-facing transaction carrying either a Deposit's Collection or one Withdrawal Transfer Attempt; each Deposit has at most one, while a Withdrawal may have sequential transactions but at most one active attempt. It is distinct from both owning business records. _Avoid_: Deposit Transaction, Withdrawal Transaction, Recharge Transaction

**Payment Transaction Amount**: The operation-dependent amount of a Payment Transaction: a Collection snapshots Collection Amount, while a Transfer snapshots Transfer Amount. _Avoid_: Trade Amount, Provider Amount

**Payment Transaction ID**: The database identity of a Payment Transaction. It is distinct from the Payment Transaction Number sent through Provider protocols.

**Payment Transaction Number**: The globally unique, immutable merchant reference generated by Novum for a Payment Transaction. Retrying the same transaction reuses it, while a later Transfer Attempt receives a new number. _Avoid_: Transaction ID, Txn ID

**Payment Transaction Type**: The business-resource classification of a Payment Transaction: `DEPOSIT` or `WITHDRAWAL`. Together with Reference ID it identifies the owning business record and is distinct from Payment Operation. _Avoid_: Payment Operation, Provider Type

**Payment Transaction Reference**: The polymorphic pairing of Payment Transaction Type and `refId` that identifies the Deposit or Withdrawal owning a Payment Transaction. It uniquely identifies a Collection Payment Transaction for a Deposit but is intentionally repeatable across sequential Transfer Attempts for one Withdrawal. _Avoid_: Deposit ID column, Withdrawal ID column

**Provider Transaction Number**: The Provider-assigned reference for a Payment Transaction. It is distinct from Novum's Payment Transaction Number. _Avoid_: Payment Transaction Number

**Initiated At**: The UTC instant, represented at whole-second precision, at which Novum initiates a Payment Transaction with the Provider. _Avoid_: Order Date, Apply Date, Requested At

**Payment Operation**: The Provider operation carried by a Payment Transaction: `COLLECTION` receives funds for a Deposit, while `TRANSFER` sends funds for a Withdrawal. It is distinct from Payment Provider and Payment Transaction Type. _Avoid_: Business Type, Provider Type

**Payment Transaction Status**: The Provider-transaction lifecycle state: `IN_PROGRESS` has no final outcome, `COMPLETED` has applied success, `FAILED` has conclusive failure or rejection, and Collection-only `CLOSED` prevents local continuation while accepting a late success. A failed Transfer transaction ends its Transfer Attempt but not its Withdrawal, whose own status determines whether an `IN_PROGRESS` Transfer may still be dispatched. _Avoid_: Pending, Processing, Succeeded

### Provider Callbacks

**Collection Redirect URL**: The Mobile destination to which the Provider redirects the Customer after Checkout. Mobile supplies it for a Deposit request, subject to the backend's configured Mobile-origin boundary. _Avoid_: Payment Redirect URL, Return URL, Callback URL

**Collection Callback**: The asynchronous Provider notification reporting a Collection result. It is handled independently from a Transfer Callback. _Avoid_: Payment Callback, Deposit Callback, Pay-in Callback

**Collection Callback URL**: The backend-generated endpoint through which the Provider sends a Collection Callback. It is distinct from the Customer browser's Collection Redirect URL. _Avoid_: Payment Callback URL, Return URL

**Transfer Callback**: The asynchronous Provider notification reporting a Transfer result. It is handled independently from a Collection Callback. _Avoid_: Payment Callback, Withdrawal Callback, Payout Callback

**Transfer Callback URL**: The backend-generated endpoint through which the Provider sends a Transfer Callback. _Avoid_: Payment Callback URL, Return URL

**Callback Processing Result**: The result after a verified Collection Callback or Transfer Callback reaches its business processor: `APPLIED`, `DUPLICATE`, or `OUTCOME_CONFLICT`. It is distinct from verification or processing failures and from the Provider transaction outcome. _Avoid_: Payment Callback Result, Callback Outcome, Verification Result

**Callback Acknowledgement**: The Provider-protocol response written after Novum processes a Collection Callback or Transfer Callback. It is not persisted and is distinct from Callback Processing Result. _Avoid_: Callback Response, Ack Result

### Withdrawals And Transfers

**Withdrawal**: A Customer's request to remove funds through a Withdrawal Account, including review and final lifecycle, fulfilled by a successful Transfer. The Chinese product label remains “提现”. _Avoid_: Cash Out, Transfer

**Withdrawal Transfer Initiating**: The `TRANSFER_INITIATING` Withdrawal Status entered after the active Transfer Attempt's Payment Channel and Payment Transaction Number have been fixed but before the Provider's synchronous acknowledgement of Transfer Initiation has been established. It permits retry only within that same Transfer Attempt and does not mean that the Provider accepted the Transfer or that the Transfer succeeded. _Avoid_: Transferring, Transfer Pending, Transfer Accepted

**Withdrawal Transferring**: The `TRANSFERRING` Withdrawal Status entered after the Provider has synchronously acknowledged Transfer Initiation and before a final Transfer Outcome is established. Provider acknowledgement is not payment completion. _Avoid_: Processing, Paid, Transfer Success

**Withdrawal Transfer Retry Pending**: The non-final `TRANSFER_RETRY_PENDING` Withdrawal Status entered after the active Transfer Attempt has conclusively ended without payment while the Withdrawal remains approved and held for another Admin-initiated attempt. Admin may choose any enabled Payment Channel for the next attempt; it does not release the Withdrawal Hold. _Avoid_: Transfer Failed, Approved, Retryable Error

**Withdrawal Transfer Failed**: The final `TRANSFER_FAILED` Withdrawal Status entered when Admin terminates a Withdrawal after a conclusively unsuccessful Transfer Attempt; it releases the Withdrawal Hold and cannot later become `PAID`. It is distinct from review rejection, a failed attempt, and uncertain initiation, while a contradictory later Provider notification requires incident handling. _Avoid_: Error, Exception, Rejected

**Withdrawal Termination Reason**: The required immutable Admin reason recorded when a `TRANSFER_RETRY_PENDING` Withdrawal is finally terminated as `TRANSFER_FAILED`. It is distinct from an attempt-completion reason, review-rejection reason, and editable Withdrawal Remark. _Avoid_: Transfer Error, Rejection Reason, Remark

**Transfer**: The Provider-facing operation that sends funds for a Withdrawal to its bank account through a Payment Channel and is carried by a Payment Transaction whose Payment Operation is `TRANSFER`. It is distinct from the Withdrawal business record. _Avoid_: Withdrawal, Provider Payment, Pay-out

**Transfer Attempt**: One Withdrawal execution carried by a `TRANSFER` Payment Transaction with an immutable Payment Channel Snapshot and Payment Transaction Number, rather than a separate persisted business record. A Withdrawal may have sequential attempts but at most one active attempt; uncertainty retries in place, while conclusive failure ends an attempt before another begins. _Avoid_: Withdrawal, Transfer Retry Record

**Transfer Attempt Error**: The sanitized most recent Transfer Initiation error of one Transfer Attempt. A retry may replace it and Provider acknowledgement clears it; final outcomes and reconciliation reasons remain separate facts. _Avoid_: Withdrawal Error, Transfer Outcome, Completion Reason

**Transfer Attempt History**: The Admin-only, newest-first view of every Transfer Payment Transaction belonging to one Withdrawal, including each attempt's safe channel snapshot, transaction references, status, error, and completion audit. It excludes execution credentials and is not exposed to Mobile. _Avoid_: Withdrawal History, Provider Log, Transfer Retry Log

**Transfer Initiation**: Submission of a new Transfer request to the Provider. It does not mean that funds have reached the bank account. _Avoid_: Payout, Pay, Mark Paid

**Transfer Initiation Result**: The non-null synchronous, verified Provider acknowledgement containing a Provider Transaction Number; it exists only for accepted initiation and contains no failure or uncertainty state. It is not a final Transfer Outcome. _Avoid_: Transfer Initiation Status, Transfer Status, Transfer Success, Transfer Failure

**Transfer Description**: The deterministic Provider-facing value `Withdrawal {transactionNo}` generated by the Withdrawal boundary. It is distinct from the internal Withdrawal Remark. _Avoid_: Admin Remark, Withdrawal Remark, Customer Input

**Transfer Amount**: The whole NGN amount sent to the Withdrawal Transfer Recipient. It equals the requested Withdrawal amount minus Withdrawal Fee.

**Transfer Outcome**: The Provider-reported business result `SUCCEEDED` or `FAILED`, with both Provider failure and rejection mapped to `FAILED`. It is distinct from Novum's Callback Processing Result and Payment Transaction Status.

**Withdrawal Transfer Recipient**: The Bank Code, Bank Name, Account Holder, and Account Number owned by one Withdrawal for its active or next Transfer Attempt. Admin may replace it only in a retryable non-active state; the change never updates the saved Withdrawal Account. _Avoid_: Transfer Beneficiary, Receiver, Withdrawal Account

**Payment Transaction Request Data**: The most recent Provider request body recorded for a Collection or Transfer Initiation. A retry of the same Transfer Attempt replaces the request and clears its prior response before any new response is recorded; Secrets and transport-only metadata remain excluded. _Avoid_: Callback Payload, Command DTO, Recipient Snapshot

**Payment Transaction Response Data**: The most recent synchronous Provider response body recorded for a Collection or Transfer Initiation, including invalid or unsuccessful responses. A retry clears the old value first, so an attempt that receives no new body retains no response data; asynchronous deliveries remain Provider Callback Logs. _Avoid_: Callback Payload, Transfer Outcome, API Response

**Withdrawal Account**: A Customer's optional saved cardholder, bank, and account-number combination; a Customer may bind the single record once with Customer Payment Password, while Admin may create it when absent or replace it without that password. It cannot be deleted or unbound. _Avoid_: Customer Withdrawal Account List, Multiple Withdrawal Accounts, Customer Withdrawal Account Update

**Bank Account Identity**: The pairing of a Payment Bank ID and a country-neutral Account Number, globally unique among Withdrawal Accounts. The same Account Number under different Payment Bank routes forms different identities; an Admin update of a Withdrawal Account releases its previous identity and claims its replacement. _Avoid_: Account Number alone, Bank Code plus Account Number

**Withdrawal Recipient Change Log**: The append-only evidence created when Admin replaces a Withdrawal Transfer Recipient, retaining the reason, Admin identity, time, and complete before-and-after values. Changing a saved Withdrawal Account does not create this log. _Avoid_: Withdrawal Account Change Log, Withdrawal Bank Information Change, Bank Edit History

**Payment Bank**: An enabled-or-disabled bank configuration identified independently from Payment Channel by Payment Bank ID and Bank Code; Channel Tags may recommend but never restrict Payment Channels. Disablement blocks new account bindings and Withdrawals but does not alter already-snapshotted Withdrawal bank facts. _Avoid_: Withdrawal Bank, Payment Channel Bank, Bank Institution

**Channel Tag**: A positive-integer recommendation marker on a Payment Bank that may prioritize a matching enabled Payment Channel. It creates no association or selection restriction. _Avoid_: Payment Channel Association, Channel ID Reference, Supported Channel

**Payment Bank Import**: The atomic Admin batch operation that creates new Payment Banks and merges one batch-level Channel Tag set into existing banks identified by Bank Code. Any invalid row rejects the whole batch. _Avoid_: Partial Bank Import, Batch Enable

**Withdrawal Amount Option**: A predefined amount a Customer may select when submitting a Withdrawal. Customers cannot enter an arbitrary amount, and each option must remain within the configured Withdrawal range.

**Withdrawal Fee**: The percentage-based charge calculated from the requested Withdrawal amount and rounded `HALF_UP` to a whole NGN amount. The fee and resulting net payout are fixed at submission.

**Withdrawal Submission Time Zone**: The Admin-configured IANA Time Zone ID in which the Withdrawal Submission Window is evaluated, defaulting to `Africa/Lagos`. It is independent of the Work Schedule Time Zone and is never supplied by a Customer or Customer Session. _Avoid_: Customer Time Zone, Browser Time Zone, Server Time Zone

**Withdrawal Submission Window**: The optional weekly schedule that determines when a Customer may submit a Withdrawal, evaluated in the Withdrawal Submission Time Zone. The same configured Allowed Weekdays and daily time range drive backend enforcement and Mobile presentation; clearing the schedule removes the restriction. _Avoid_: Withdrawal Processing Window, Withdrawal Time Limit

**Withdrawal Hold**: The full requested Withdrawal amount removed from available balance when a pending Withdrawal is created. The non-final Withdrawal represents the held funds; approval and Transfer do not deduct them again.

**Withdrawal Release**: The one-time restoration of the full Withdrawal Hold when a Withdrawal reaches `REJECTED` or `TRANSFER_FAILED`. It atomically restores available balance and appends a `WITHDRAWAL_RELEASE` ledger entry without increasing Customer Withdrawal Total. _Avoid_: Withdrawal Refund, Transfer Refund

**Customer Withdrawal**: The persisted request that Admin may reject only from `PENDING` or `APPROVED`; after a Transfer Attempt begins, conclusive failure enters `TRANSFER_RETRY_PENDING`, and Admin may terminate it as `TRANSFER_FAILED` only without an active attempt. `REJECTED`, `PAID`, and `TRANSFER_FAILED` are final and permit no further Transfer or Customer cancellation, so released funds require a new Withdrawal.

**Withdrawal Completion**: The one-time business transition triggered by a verified successful Transfer Callback or Transfer Reconciliation. It completes the Payment Transaction, marks the Withdrawal paid, and increases Customer Withdrawal Total without allowing repeated effects. _Avoid_: Mark Paid, Payout Completion

## Market

**Earning Product**: A purchasable Market offering with a Product Category, Product Level, period, principal amount, Daily Earning Rate, Managed Image, and enabled or disabled state. _Avoid_: Device, Device Plan, Investment Product

**Product Category**: The grouping that owns and organizes Earning Products. Its globally unique business identifier is the Product Category Code; an Earning Product has no independent code. _Avoid_: Product Type, Category Type

**Product Level**: The Earning Product's integer level within one Product Category. It is distinct from Referral Level. _Avoid_: VIP Level, Device Level

**Daily Earning Rate**: The percentage used to calculate one Work Date's earning from an order's principal amount. The result follows the Financial Amount Rule and has a `0.01` NGN minimum.

**Customer Daily Earning Rate Override**: An optional, Admin-managed Customer-level Daily Earning Rate from `0.01%` through `100.00%`, with at most two fractional digits, resolved whenever Complete Work generates an earning; it replaces every Earning Product's rate for that Customer, including existing orders, without changing previously generated earnings. An authorized Admin may set, replace, or clear it; only `null` means absent, each Earning Product's own rate then applies, and the Customer cannot edit it. _Avoid_: Customer Earning Ratio, Customer Product Rate

**Customer Earning Product Order**: The Customer's time-bounded purchase record for one Earning Product. Its principal remains in the order permanently; only generated Earning Balance can be transferred out. _Avoid_: Device Order, Investment Order

**Product Order Number**: The globally unique, immutable, server-generated display identity of a Customer Earning Product Order. It encodes no Customer, Product, or date semantics. _Avoid_: Transaction Number

**Customer Earning Product Ledger Entry**: An append-only record of one order-related `TRANSFER_IN`, `EARNING`, or `TRANSFER_OUT`. It retains immutable order, Customer, Product, and Product Level associations and remains distinct from the Customer Balance Ledger. _Avoid_: Device Fund Activity, Generic Transaction

**Earning Balance**: The cumulative earning amount belonging to an order that has not been transferred into the Customer's available balance. It excludes the order principal. _Avoid_: Wallet Balance, Withdrawal Balance

**Product Earnings Transfer**: The Customer operation that verifies Customer Payment Password and atomically moves a positive amount from one order's Earning Balance into available balance with matching Product and Customer Ledger Entries. It never returns or reduces the order principal. _Avoid_: Withdrawal, Principal Redemption

**Purchase**: The Customer operation that verifies Customer Payment Password, deducts the Earning Product amount from available balance, and creates a Customer Earning Product Order. _Avoid_: Join, Activate, Subscribe

**Complete Work**: The Customer operation that claims the current Work Date's earning for one in-progress order. It can succeed once per order and Work Date when the global Work Schedule permits it. _Avoid_: Start Device, Activate Plan, Daily Check-in

**Work Schedule Time Zone**: The Admin-configured IANA Time Zone ID used to evaluate Work Schedule availability and Work Date, calculate new order expiry, and date Complete Work earnings, defaulting to `Africa/Lagos`; persisted timeline points remain UTC Instants. It is independent of the Withdrawal Submission Time Zone and is never supplied by a Customer or Customer Session. _Avoid_: Customer Time Zone, Browser Time Zone, Server Time Zone

**Work Date**: The calendar date in the Work Schedule Time Zone on which one Customer Earning Product Order can Complete Work at most once, with no rolling 24-hour interval between adjacent dates. A new earning requires its Work Date to be strictly later than the order's last earning date, so a Time Zone rollback cannot recreate an earlier earning. _Avoid_: UTC Date, Rolling 24-hour Window, Customer Local Work Date

**Work Schedule**: The single global Allowed Weekdays configuration, defaulting to Monday through Saturday, that permits Complete Work for each selected full calendar day from local midnight to the next local midnight in the Work Schedule Time Zone. Selecting all weekdays permits every day, while an empty set pauses all Complete Work; a disallowed date earns nothing, cannot be made up later, and still consumes the order's continuous period. _Avoid_: Product Work Schedule, Customer Work Schedule

**Used Product**: An Earning Product for which at least one Customer Earning Product Order has been successfully created. Use is permanent, prevents Product deletion, and makes its period, amount, and Daily Earning Rate immutable while name, image, and status remain editable.

**Order Status**: The derived lifecycle state of a Customer Earning Product Order: `IN_PROGRESS` before `endTime`, and `EXPIRED` at or after `endTime`. `endTime` is authoritative; status is not independently persisted.

## Referrals

**Referral Tier**: A Customer's reward-rate tier, advanced by the number of Qualified Direct Referrals and used to calculate rewards on a direct referral's Deposits. The tiers are regular, gold, platinum, and diamond; regular has a zero Referral Tier Reward rate. _Avoid_: Referral Reward Tier, Membership Tier, Benefit Tier, Invitation Benefit Tier

**Referral Tier Progression**: The ascending regular-to-gold-to-platinum-to-diamond path driven by Qualified Direct Referral count, with automatic progression disabled until Admin enables it. Once enabled, each new qualification can advance the Customer by at most one tier. _Avoid_: Automatic Tier by Default

**Managed Referral Tier**: One of the three Admin-maintained Referral Tiers: gold, platinum, or diamond. Regular is the Customer's implicit default and is not a managed tier record.

**Qualified Direct Referral**: A directly referred Customer whose first successful Deposit has completed, contributing at most once to the direct inviter's qualification count. The qualifying completed Deposit is final in the current scope.

**Invitation Code**: A globally unique six-digit numeric code assigned to a Customer for registration binding. Leading zeroes are significant; `000000` is invalid. _Avoid_: Referral Code, Invite Token

**Invitation Code Immutability**: A Customer's Invitation Code is assigned at creation and cannot be changed through Customer or Admin workflows. Only an audited exceptional data repair may correct an invalid assignment.

**Referrer**: The immutable direct inviter of a Customer and the source of truth for direct invitation ownership. The three-level Referral Relationships are derived from it. _Avoid_: Parent Account

**Referral Relationship**: One derived ancestry record from an ancestor Customer to a referred Customer at exactly L1, L2, or L3. The ancestor/referred pair is unique and supports team and reward queries without recursive traversal.

**Team Customer**: A referred Customer viewed from one ancestor Customer's team. It is one `Referral Relationship` projection identified by the ancestor, referred Customer, and level, and is used for team-customer pagination. _Avoid_: Customer Team

**Customer Team**: The aggregate of Team Customers owned by one Customer across L1, L2, and L3. It is the Customer-facing team resource, rather than one individual Team Customer relationship. _Avoid_: Team Customer

**Referral Level Reward**: A Deposit-funded reward independently calculated for the depositor's L1, L2, and L3 referrers using the configured rate for each relationship level. _Avoid_: Level Rebate, Level Commission

**Referral Tier Reward**: A Deposit-funded reward calculated only for the depositor's direct referrer using that referrer's current Referral Tier rate. _Avoid_: Tier Rebate, Benefit Reward

**Deposit Completion**: The one-time atomic transition, initiated by a validated provider callback or Admin Deposit Completion, that marks the Payment Transaction completed and the Deposit paid, credits the Customer balance, records the balance ledger, applies both Referral Reward programs, and evaluates first-Deposit qualification. Repeated completion attempts cannot perform these effects again.

**Final Deposit**: A completed Deposit whose funds, qualification effects, and Referral Rewards are final. The current scope has no Deposit refund or reversal workflow.

**Customer Balance Ledger**: The append-only evidence of Customer available-balance movements. The current balance remains authoritative on the Customer rather than being reconstructed by replay; see [ADR-0032](../../docs/adr/0032-keep-customer-balance-as-a-snapshot-with-ledger-evidence.md).

**Ledger Reference**: The identity of the business record that caused a Customer Balance Ledger Entry. The entry type determines what resource the reference identifies, and the same type and reference can affect one Customer only once. _Avoid_: Generic Source

**Deposit Ledger Entry**: An income entry linked to a Payment Transaction. Deposit Principal uses type `DEPOSIT`; a nonzero Deposit Gift uses a separate type `DEPOSIT_GIFT`.

**Referral Reward Ledger Entry**: An independent income entry for one Referral Level Reward or Referral Tier Reward, linked to the Payment Transaction that caused it. The two programs are never merged into one ledger entry.

**Platform-Funded Referral Reward**: A Referral Level Reward or Referral Tier Reward credited by the platform in addition to the depositor's Deposit Credit. It never reduces the depositor's principal, gift, or balance credit, and no separate platform-funds balance gates its settlement.

**Reward Settlement Order**: During Deposit Completion, the system credits the Deposit, records first-Deposit qualification, upgrades the direct referrer's Referral Tier when a threshold is reached, and then calculates the Referral Level Reward and Referral Tier Reward using the resulting current tier and the latest committed reward-rate configuration read by that completion transaction.

**Referral Level Reward Rate**: One of the backend-owned Setting values that determines the L1, L2, or L3 rate for Referral Level Reward calculation. Mobile consumes displayed configuration through APIs and does not own the setting key.
