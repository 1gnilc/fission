# Customer Platform

The Customer Platform defines the Customer-facing business model delivered through the Mobile Application and operated in part through the Admin System. Customer identity and sessions remain independent from Admin identity and sessions.

## Identity

**Customer**: A person identity that uses the Customer Platform through the Mobile Application and does not inherit administrator roles, navigation, or session contracts. _Distinct from_: Admin User. _Avoid_: Mobile User, End User, App User

**Customer Session**: The authenticated login state of a Customer. It is independent of an Admin Session and can be refreshed or revoked without changing the Customer identity.

**Customer Online Presence**: The Customer-level indication that a Customer Session accessed current Customer information within the previous 15 minutes, shared by all Customer Sessions. Qualifying activity renews it, while ending one Session does not clear presence created by another Session.

**Customer Active Time**: The instant captured with the most recent Customer Active Network snapshot when Customer Online Presence changes from offline to online. It is shared by all Customer Sessions, retained after presence expires, unknown before the first transition, and distinct from login time and Customer Activity Hour.

**Client IP**: The network address attributed to a Customer request for presence, registration, and audit. It may be a valid forwarded address, the direct peer address, or unknown when neither is available. _Avoid_: Proxy IP

**Customer Access Baseline Role**: The mandatory built-in `customer` role retained by every non-deleted Customer, including a Customer whose account status is disabled. _Avoid_: Customer Admin Role, Mobile User Role

**Country Calling Code**: The international telephone prefix that qualifies a Customer's national phone number. Customer registration and login submit only the string codes `"1"` and `"234"`; interface language is independent of this value. _Avoid_: Area Code, Registration Market, Language Code

**Customer Phone Identity**: The unique pairing of Country Calling Code and national phone number used for registration and login. A Customer has no separate username or concatenated full-phone identity. _Avoid_: Username, Full Phone String

**Phone Validation**: Customer Phone Identity validation that Country Calling Code and national phone number contain only the permitted digits and lengths, without trimming or inferring a national numbering plan. Mobile limits selection to supported Country Calling Codes, while the backend owns the final validity decision.

**Customer Password Rule**: A Customer password is 8-64 characters, contains at least three of uppercase letters, lowercase letters, digits, and special characters, and contains no whitespace. The rule applies at registration and every password change; changing it keeps existing Customer Sessions.

**Customer Payment Password**: One nullable six-digit ASCII credential owned by a Customer and shared by every protected finance operation; initial setup requires a new value, while later changes require the current value. Five consecutive failures lock it for 30 minutes, while successful verification or an Admin reset clears the shared failure state and an Admin reset returns it to unset. _Avoid_: Withdrawal Account Payment Password, Withdrawal PIN

**Customer Profile**: The Customer-maintained nickname, avatar, and optional email. It excludes Customer Phone Identity, Invitation Code, Referral Relationships, Referral Tier, Customer Account Status, financial values, and login password.

**Customer Account Status**: The enabled or disabled access state of a Customer, distinct from any financial restriction. Disabled status revokes Customer Sessions and blocks Customer-initiated access while preserving identity, financial records, Referral Relationships, passive rewards, qualification counting, and tier progression; re-enabling requires a new login. _Avoid_: Reward Status, Financial Freeze

**Real Customer Classification**: The Admin-managed classification of whether a Customer's own facts contribute to the Admin homepage's Operational Statistics, defaulting to real. The current classification retroactively includes or excludes that Customer's historical statistical contribution without determining the acquisition category of referred Customers or changing Customer access, Referral Relationships, team business counts, qualification progress, booked rewards, financial processing, or durable business records. _Distinct from_: Customer Agent Classification. _Avoid_: Customer Account Status, Financial Eligibility, Reward Status

**Customer Agent Classification**: The Admin-managed classification of a Customer as an agent or non-agent, defaulting to non-agent and independent of Real Customer Classification, Customer Account Status, and Referral Tier. A Referrer's current classification determines whether their referred Customers' historical acquisition contributions belong to Direct or Invited Operational Statistics; it does not determine whether the Referrer's own facts are counted.

**Customer Activity Hour**: The durable fact that the existing Customer Online Presence touch flow ran for one Customer in one UTC hour. At most one fact exists per Customer and UTC hour; it supports historical activity statistics but does not replace current Redis-backed Customer Online Presence. _Avoid_: Customer Session, Login Record, Current Online Status

## Scheduling

**Allowed Weekdays**: The Admin-selected set of weekdays on which an owning weekly schedule permits its operation. Withdrawal submission and Complete Work have separate Allowed Weekdays configurations. _Avoid_: Weekday Range, Start Weekday, End Weekday

## Editorial Content

**External Content Image**: An image embedded in editorial rich text by a directly referenced external URL, retaining the external source's delivery lifecycle. It is not uploaded or confirmed through the Fission image lifecycle. _Distinct from_: Managed Image.

**Banner**: An Admin-managed carousel resource that references a Managed Image and is presented by Mobile while enabled. Its ordering is explicit and independent of creation time.

**News**: A localized editorial article with a cover image, publication time, and view count. Mobile exposes only enabled News resources.

**Customer Support Settings**: The Admin-managed support hours, direct Telegram support link, Telegram Bot support link, broadcast Telegram channel link, and optional Third-Party Customer Support presented by Mobile. Direct support, Bot support, and the broadcast channel are distinct destinations; Mobile owns the fixed localized guidance explaining when to contact the Bot.

**Third-Party Customer Support**: An optional Admin-configured external support service available throughout Mobile to both anonymous visitors and Customers, alongside the existing Telegram destinations. It is absent when no service is configured.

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

**Announcement Presentation Queue**: The ordered collection of Applicable Announcements fixed for one Mobile load and presented one item at a time; see [ADR-0031](../../docs/adr/0031-present-applicable-announcements-as-a-runtime-queue.md). Announcement Acknowledgement advances through the queue until it is exhausted.

**Announcement Acknowledgement**: The single Customer-facing outcome shared by confirming or closing an Announcement. It is identified by Announcement ID and exists only for the current Mobile application runtime; the two controls do not create distinct business states, and the outcome is not a persistent or identity-scoped receipt. _Avoid_: Announcement Read Receipt, Announcement Close Result, Announcement Confirm Result

## Finance

### Money And Deposits

**Platform Currency**: The single currency used for Customer Balance and financial records. The current Platform Currency is Nigerian naira (`NGN`) for every Customer, independent of Country Calling Code.

**Financial Amount Rule**: Platform Currency amounts use exact fixed-point values with a six-fractional-digit canonical storage scale, never binary floating-point values. Frontend JSON uses exact decimal strings with insignificant trailing zeroes removed and at least two fractional digits retained; storage scale is never exposed as presentation padding. Each owning workflow independently restricts its business precision: Deposit requests use at most two fractional digits, Provider Collection payments may use up to six, and Withdrawal and Transfer amounts use whole NGN.

**Customer Balance**: The authoritative current amount available to a Customer for supported Customer operations. It is a snapshot rather than a value reconstructed from the Customer Balance Ledger; see [ADR-0032](../../docs/adr/0032-keep-customer-balance-as-a-snapshot-with-ledger-evidence.md).

**Deposit**: A Customer's request to add funds, including its pending, paid, or cancelled lifecycle, funded by a successful Collection. The Chinese product label remains “充值”. _Distinct from_: Collection. _Avoid_: Recharge, Top Up

**Collection**: The Provider-facing operation that receives external funds for a Deposit through a Payment Channel and is carried by a Payment Transaction. _Distinct from_: Deposit. _Avoid_: Provider Payment, Pay-in

**Collection Initiation**: Submission of a new Collection request to the Provider. It does not mean that external funds have been received. _Avoid_: Collect, Pay, Create Payment

**Collection Initiation Result**: The synchronous, validated creation result containing Checkout URL and Provider Transaction Number. It exists only when the Provider confirms that the Collection order was created; failed or uncertain initiation closes the local transaction, while a late verified success callback may still complete it. _Avoid_: Collection Status, Collection Success, Payment Result

**Collection Description**: The deterministic Provider-facing value `Deposit {transactionNo}` generated by the Deposit boundary. It does not imply that a Deposit represents a product. _Avoid_: Goods Name, Product Name, Subject, Customer Input

**Collection Amount**: The amount requested from the Customer by Collection Initiation. It equals Deposit Principal and excludes Deposit Gift and Deposit Credit.

**Collected Amount**: The exact amount that one successful Collection Callback reports the Provider received. It may differ from the Collection Amount and is applied as one Payment Sub-Transaction; current NekPay, WatchPay, and Suppay require equality, while SHPay, KakaPay, XingQiuPay, and Allpay may report a different amount. _Avoid_: Requested Amount

**Collection Outcome**: The Provider-reported result of a Collection. Current actionable payment processing applies `SUCCEEDED`; non-actionable processing, failure, and refund notifications remain distinct durable Callback Deliveries and do not create a Payment Sub-Transaction.

**Checkout URL**: The Provider URL returned by Collection Initiation and opened by the Customer to complete payment. It is distinct from the Collection Redirect URL. _Avoid_: Pay URL, Payment URL, Redirect URL

**Deposit Continuation**: Reopening the existing Checkout URL of a pending Deposit whose Collection remains in progress. It does not create a new Deposit, Payment Transaction, or Collection Initiation.

### Payment Channels And Transactions

**Payment Channel**: An enabled-or-disabled Payment Provider merchant integration for Collection and Transfer, disabled rather than deleted. Fixed-code Providers have independently editable Collection Channel Code and Transfer Channel Code, unique together with Payment Provider; SHPay and XingQiuPay use immutable Provider App ID. Allpay uses Merchant ID alone, unique together with Payment Provider, and has neither operation codes nor Provider App ID. Payment Provider remains immutable. Configuration changes affect new Payment Transactions, while initiated operations continue from Payment Channel Snapshots.

**Payment Channel Title**: The single human-readable name of a Payment Channel used by both Customer and Admin views. A Payment Channel has no separate internal name. _Avoid_: Display Name, Internal Name, Channel Name

**Payment Channel Priority**: The non-negative integer that orders current Payment Channel lists, with larger values first and equal values resolved by Payment Channel ID ascending. It defaults to zero, may be shared by multiple Payment Channels, is not part of a Payment Channel Snapshot, determines Mobile's initial Collection choice through the existing first-option behavior, and orders Provider-compatible Transfer Channel Options. _Avoid_: Payment Channel Order, Sort Order, List Priority

**Payment Provider**: The stable protocol identity that selects Provider integration behavior and qualifies Provider configuration. The supported values are `nekpay`, `watchpay`, `suppay`, `shpay`, `kakapay`, `xingqiupay`, `dxpay`, and `allpay`, displayed as NekPay, WatchPay, Suppay, SHPay, KakaPay, XingQiuPay, DxPay, and Allpay. _Avoid_: Payment Channel Type, Channel Type, Provider Display Name

**Collection Channel Code**: The Provider-assigned routing code configured for initiating Collections through one Payment Channel. It is independently editable from Transfer Channel Code.

**Transfer Channel Code**: The Provider-assigned routing code configured for initiating Transfers through one Payment Channel. It is independently editable from Collection Channel Code.

**Provider Channel Code**: The selected operation’s Provider-assigned code frozen in one Payment Transaction. It comes from Collection Channel Code for a Collection or Transfer Channel Code for a Transfer, remains unchanged for retries and callbacks, and does not belong to a Payment Bank.

**Provider App ID**: The Provider-assigned application identity configured beside Merchant ID and frozen into SHPay and XingQiuPay Payment Transaction Snapshots. It is distinct from Provider Channel Code.

**SHPay Provider Configuration**: An SHPay Payment Channel exposes Merchant ID, Provider App ID and operation secrets. The Adapter maps Merchant ID to protocol `mchtId`, maps Provider App ID to `appId`, and owns the fixed protocol values `countryCode=NG` and Collection `email=quality888@gmail.com`; those constants are not Admin configuration.

**Payment Bank Symbol**: The server-derived, globally unique merge key of a Payment Bank. It removes every ASCII space from the Bank Name and applies `Locale.ROOT` uppercase while preserving all other characters. It is never accepted from a client and is distinct from both Bank Name and Provider Bank Code. _Avoid_: Normalized Bank Name, Bank Code

**Provider Bank Code**: The Payment Provider-scoped routing code mapped to one Payment Bank. Its identity is qualified by Payment Provider, it determines whether that Provider supports the Payment Bank, and it is frozen into a Transfer Attempt's Payment Transaction when a Payment Channel is selected. It is distinct from Provider Channel Code and is never inferred from another Provider's code. See [ADR-0034](../../docs/adr/0034-separate-payment-bank-identity-from-provider-routing-codes.md). _Avoid_: Bank Code, Payment Bank Code

**Bank List Synchronization**: A Provider-sourced refresh of that Provider's bank-code mappings, distinct from manually submitted Payment Bank Import data. It retains shared Payment Bank identities and may be invoked on schedule or by an authorized Admin. Provider-supplied name variants and routing choices follow [ADR-0043](../../docs/adr/0043-preserve-bank-identity-when-provider-support-changes.md).

**Bank List Synchronization Source**: The first enabled Payment Channel with complete Bank List Query configuration in Payment Channel Priority order, whose merchant identity supplies one Payment Provider’s complete supported-bank list for a synchronization run. Multiple channels may be configured, while only the selected channel is queried per Provider in that run.

**Bank List Query Endpoint**: The Provider-defined protocol address for retrieving its complete supported-bank list.

**Bank List Query Secret**: The independently configured credential for signing a synchronization source’s bank-list requests.

**Bank Name**: The human-readable name of a Payment Bank, retained in Payment Transaction and Withdrawal snapshots to identify the bank used by that operation.

**Merchant ID**: The Provider-assigned merchant identity shared by a Payment Channel's Collection and Transfer operations. `Mch` is the canonical technical abbreviation for Merchant. _Avoid_: Merchant Account, Merchant Code

**Collection Endpoint**: The Provider-defined protocol address to which a Payment Channel submits Collection requests. _Avoid_: Collection Gateway, Deposit Gateway

**Collection Secret**: The Payment Channel credential used only to sign and verify Collection protocol messages. _Avoid_: Collection Key, Deposit Secret

**Transfer Endpoint**: The Provider-defined protocol address to which a Payment Channel submits Transfer requests. _Avoid_: Transfer Gateway, Payout Gateway

**Transfer Secret**: The Payment Channel credential used only to sign and verify Transfer protocol messages. _Avoid_: Transfer Key, Payout Secret

**Payment Channel Query Capability**: One optional Provider query operation supported by a Payment Channel: Collection Order Query, Transfer Order Query, Mch Balance Query, or Bank List Query. Each capability is available only when the Provider supports it and its independent Secret is configured. The Endpoint belongs to the Provider protocol, while the current operation-specific Secret is read when a query runs rather than reused from another operation or copied into a Payment Transaction Snapshot. _Avoid_: Derived Query URL, Shared Query Key

**Collection Order Query Endpoint**: The Provider-defined protocol address to which a Payment Channel submits Collection Order Queries. _Avoid_: Collection Query URL, Collection Endpoint

**Collection Order Query Secret**: The optional Payment Channel credential used only to sign and verify Collection Order Query protocol messages. It is configured together with the Collection Order Query Endpoint. _Avoid_: Collection Secret, Collection Query Key

**Transfer Order Query Endpoint**: The Provider-defined protocol address to which a Payment Channel submits Transfer Order Queries. _Avoid_: Transfer Query URL, Transfer Endpoint

**Transfer Order Query Secret**: The optional Payment Channel credential used only to sign and verify Transfer Order Query protocol messages. It is configured together with the Transfer Order Query Endpoint. _Avoid_: Transfer Secret, Transfer Query Key

**Mch Balance Query Endpoint**: The Provider-defined protocol address to which a Payment Channel submits Mch Balance Queries. _Avoid_: Balance Query URL, Transfer Endpoint

**Mch Balance Query Secret**: The optional Payment Channel credential used only to sign and verify Mch Balance Query protocol messages. It is configured together with the Mch Balance Query Endpoint. _Avoid_: Collection Secret, Transfer Secret, Balance Query Key

**Payment Channel Snapshot**: The immutable Payment Channel display, credentials, and resolved Provider operation address frozen in a Payment Transaction at creation. Collection, Transfer, their callbacks, and history use this snapshot rather than later channel state; Payment Channel Query Capability configuration is not part of the snapshot. _Avoid_: Deposit Channel Snapshot, Operation Endpoint, Operation Secret

**Deposit Amount Option**: A predefined amount a Customer must select when initiating a Deposit, with its associated gift amount. The selected amount and gift are snapshotted into the Deposit and do not change with later option administration.

**Deposit Principal**: The Customer-selected target amount of a Deposit. It determines the Deposit Gift threshold but does not cap Collected Amount or cumulative Paid Amount.

**Paid Amount**: The exact cumulative amount of all successful Collection Payment Sub-Transactions belonging to one Deposit. It may be below, equal to, or above Deposit Principal and never includes Deposit Gift.

**Ever-Deposited Customer**: A Customer with at least one Deposit whose status is `PAID`. The earliest such Deposit's Paid Time establishes when the Customer first became Ever-Deposited. This is a permanent historical Customer fact independent of Customer Account Status, Real Customer Classification, and Referral Relationships. _Avoid_: Qualified Customer, Valid Customer, Customer Who Has Deposited

**Deposit Gift**: The platform-funded amount applied exactly once when Paid Amount first reaches or exceeds Deposit Principal. It contributes to Deposit Credit but not Customer Deposit Total.

**Deposit Credit**: The cumulative amount added to Customer Balance for a Deposit, consisting of Paid Amount plus the Deposit Gift after its threshold has been reached.

**Customer Deposit Total**: The cumulative successful Collection Payment Sub-Transaction amount of a Customer. It excludes Deposit Gift, Registration Gift, Referral Rewards, and every other balance movement.

**Customer Withdrawal Total**: The cumulative requested amount of a Customer's paid Withdrawals. It excludes rejected or transfer-failed Withdrawals and never decreases while paid Withdrawals remain final.

**Registration Gift**: A one-time income credited to a newly registered Customer from the configured Setting. It is recorded as its own ledger type and exists only when the registration transaction commits.

**Payment Transaction**: The shared Provider-facing transaction carrying either a Deposit's Collection or one Withdrawal Transfer Attempt; each Deposit has at most one, while a Withdrawal may have sequential transactions but at most one active attempt. It is distinct from both owning business records. _Avoid_: Deposit Transaction, Withdrawal Transaction, Recharge Transaction

**Payment Transaction Amount**: The operation-dependent amount of a Payment Transaction: a Collection snapshots Collection Amount, while a Transfer snapshots Transfer Amount. _Avoid_: Trade Amount, Provider Amount

**Payment Transaction Number**: The globally unique, immutable merchant reference generated by Fission for a Payment Transaction. Retrying the same transaction reuses it, while a later Transfer Attempt receives a new number. _Avoid_: Transaction ID, Txn ID

**Payment Sub-Transaction**: One immutable, verified business result beneath a Payment Transaction. A Collection Sub-Transaction is one `INITIAL` or `REPEAT` successful payment; a Transfer Sub-Transaction is the single final `SUCCEEDED` or `FAILED` result. Callback retries reuse the same Sub-Transaction.

**Payment Number**: The Provider-issued payment-level identity of a Payment Sub-Transaction. SHPay uses `reference`; current NekPay, WatchPay, Suppay, KakaPay, XingQiuPay, DxPay, and Allpay reuse their Provider Transaction Number because each parent transaction carries one payment. A REPEAT Collection requires a Payment Number.

**Collection Payment Type**: The classification of a successful Collection Payment Sub-Transaction as `INITIAL` or `REPEAT`. INITIAL success completes the parent Payment Transaction and marks the Deposit paid; REPEAT success adds funds without changing those states.

**Payment Transaction Type**: The business-resource classification of a Payment Transaction: `DEPOSIT` or `WITHDRAWAL`. Together with the owning business record's identity, it forms the Payment Transaction Reference. _Distinct from_: Payment Operation. _Avoid_: Provider Type

**Payment Transaction Reference**: The polymorphic pairing of Payment Transaction Type and the owning Deposit or Withdrawal identity; see [ADR-0025](../../docs/adr/0025-use-a-polymorphic-payment-transaction-reference.md). It is unique for a Deposit's Collection but repeatable across a Withdrawal's sequential Transfer Attempts.

**Provider Transaction Number**: The Provider-assigned reference for a Payment Transaction. _Distinct from_: Payment Transaction Number

**Initiated At**: The UTC instant at which Fission initiates a Payment Transaction with the Provider. _Avoid_: Order Date, Apply Date, Requested At

**Payment Operation**: The Provider operation carried by a Payment Transaction: `COLLECTION` receives funds for a Deposit, while `TRANSFER` sends funds for a Withdrawal. It is distinct from Payment Provider and Payment Transaction Type. _Avoid_: Business Type, Provider Type

**Payment Transaction Status**: The Provider-transaction lifecycle state: `IN_PROGRESS` has no applied initial or final outcome, `COMPLETED` has applied INITIAL Collection success or Transfer success, `FAILED` has conclusive Transfer failure, and Collection-only `CLOSED` prevents local continuation while accepting a late INITIAL success. COMPLETED Collection transactions continue to accept distinct REPEAT Sub-Transactions.

### Provider Callbacks

**Collection Redirect URL**: The Mobile destination to which the Provider redirects the Customer after Checkout. Mobile supplies it for a Deposit request, subject to the backend's configured Mobile-origin boundary. _Avoid_: Payment Redirect URL, Return URL, Callback URL

**Collection Callback**: The asynchronous Provider notification reporting a Collection result. It is handled independently from a Transfer Callback. _Avoid_: Payment Callback, Deposit Callback, Pay-in Callback

**Collection Callback URL**: The backend-generated endpoint through which the Provider sends a Collection Callback. It is distinct from the Customer browser's Collection Redirect URL. _Avoid_: Payment Callback URL, Return URL

**Transfer Callback**: The asynchronous Provider notification reporting a Transfer result. It is handled independently from a Collection Callback. _Avoid_: Payment Callback, Withdrawal Callback, Payout Callback

**Transfer Callback URL**: The backend-generated endpoint through which the Provider sends a Transfer Callback. _Avoid_: Payment Callback URL, Return URL

**Callback Processing Result**: The diagnostic result of one Provider Callback Delivery: `APPLIED`, `RECORDED`, `DUPLICATE`, `INVALID`, `CONFLICT`, or `PROCESSING_FAILED`. It is distinct from Payment Sub-Transaction Outcome and Payment Transaction Status.

**Callback Acknowledgement**: The Provider-protocol response written after Fission processes a Collection Callback or Transfer Callback. _Distinct from_: Callback Processing Result. _Avoid_: Callback Response, Ack Result

### Withdrawals And Transfers

**Withdrawal**: A Customer request to remove whole NGN funds through a Withdrawal Account, represented by one held and reviewed business record and fulfilled by a successful Transfer. The Chinese product label remains “提现”. _Distinct from_: Transfer. _Avoid_: Customer Withdrawal, Cash Out

**Withdrawal Eligibility**: The permanent Customer qualification acquired by completing at least one Purchase. Product Order expiry does not remove it, and a Customer without the qualification is guided to become a VIP. _Avoid_: Active Product Requirement, Product Expiry Requirement

**Withdrawal Status**: The lifecycle state of a Withdrawal: `PENDING`, `APPROVED`, `TRANSFER_INITIATING`, `TRANSFERRING`, `TRANSFER_RETRY_PENDING`, `REJECTED`, `PAID`, or `TRANSFER_FAILED`. `TRANSFER_INITIATING` permits retry only within its fixed Transfer Attempt before Provider acknowledgement, `TRANSFERRING` means acknowledged but not paid, and conclusive failure enters `TRANSFER_RETRY_PENDING` while retaining the Withdrawal Hold and permitting another Payment Channel and attempt; Admin may reject only `PENDING` or `APPROVED` and may terminate retry pending only without an active attempt, while `REJECTED`, `PAID`, and `TRANSFER_FAILED` are final and Customers cannot cancel a Withdrawal. _Avoid_: Transfer Status

**Withdrawal Rejection Reason**: The optional Admin explanation recorded when a `PENDING` or `APPROVED` Withdrawal is rejected. Omitting it does not change Withdrawal Release, and it is distinct from Withdrawal Termination Reason, an attempt-completion reason, and editable Withdrawal Remark.

**Withdrawal Termination Reason**: The required immutable Admin reason recorded when a `TRANSFER_RETRY_PENDING` Withdrawal is finally terminated as `TRANSFER_FAILED`. It is distinct from an attempt-completion reason, Withdrawal Rejection Reason, and editable Withdrawal Remark. _Avoid_: Transfer Error, Rejection Reason, Remark

**Transfer**: The Provider-facing operation that sends funds for a Withdrawal to its bank account through a Payment Channel and is carried by a Payment Transaction whose Payment Operation is `TRANSFER`. _Distinct from_: Withdrawal. _Avoid_: Provider Payment, Pay-out

**Transfer Attempt**: One execution of a Withdrawal's Transfer, identified by its Payment Transaction, immutable Payment Channel Snapshot, and Payment Transaction Number; see [ADR-0027](../../docs/adr/0027-allow-sequential-transfer-attempts-per-withdrawal.md). A Withdrawal may have sequential attempts but at most one active attempt. _Distinct from_: Withdrawal. _Avoid_: Transfer Retry Record

**Transfer Attempt Error**: The sanitized most recent Transfer Initiation error of one Transfer Attempt. A retry may replace it and Provider acknowledgement clears it; final outcomes and reconciliation reasons remain separate facts. _Distinct from_: Transfer Outcome. _Avoid_: Withdrawal Error, Completion Reason

**Transfer Initiation**: Submission of a new Transfer request to the Provider. It does not mean that funds have reached the bank account. _Avoid_: Payout, Pay, Mark Paid

**Transfer Initiation Result**: The non-null synchronous, verified Provider acknowledgement containing a Provider Transaction Number; it exists only for accepted initiation and contains no failure or uncertainty state. It is not a final Transfer Outcome. _Avoid_: Transfer Initiation Status, Transfer Status, Transfer Success, Transfer Failure

**Transfer Description**: The deterministic Provider-facing description generated by the Withdrawal boundary for a Transfer. _Distinct from_: Withdrawal Remark. _Avoid_: Admin Remark, Customer Input

**Transfer Amount**: The whole NGN amount sent to the Withdrawal Transfer Recipient. It equals the requested Withdrawal amount minus Withdrawal Fee.

**Transfer Outcome**: The Provider-reported business result `SUCCEEDED` or `FAILED`, with both Provider failure and rejection mapped to `FAILED`. It is distinct from Fission's Callback Processing Result and Payment Transaction Status.

**Withdrawal Transfer Recipient**: The Payment Bank identity, Bank Name, Account Holder, Account Number, and Withdrawal Contact Phone owned by one Withdrawal for its active or next Transfer Attempt. Admin may replace it only with no active Transfer Attempt while Withdrawal Status is `PENDING`, `APPROVED`, or `TRANSFER_RETRY_PENDING`; the change never updates the saved Withdrawal Account. Provider Bank Code is resolved and frozen only when a Payment Channel creates a Transfer Attempt. _Distinct from_: Withdrawal Account. _Avoid_: Transfer Beneficiary, Receiver

**Withdrawal Account**: A Customer's optional saved Account Holder, Payment Bank, Account Number, and Withdrawal Contact Phone combination. A Customer may bind the single record once with Customer Payment Password, while Admin may create it when absent or replace it without that password; Customer and Admin account management offer no deletion or unbinding operation. _Avoid_: Customer Withdrawal Account List, Multiple Withdrawal Accounts, Customer Withdrawal Account Update

**Withdrawal Contact Phone**: A real recipient phone stored as a Country Calling Code and national number, independently of Customer Phone Identity. Supported calling codes have separate national-length rules; currently `234` requires exactly ten ASCII digits, producing thirteen digits when concatenated for a Provider. The saved Withdrawal Account supplies the phone snapshot for a new Withdrawal. _Distinct from_: Customer Phone Identity, generated Provider contact details

**Bank Account Identity**: The pairing of a Payment Bank and a country-neutral Account Number, globally unique among Withdrawal Accounts. The same Account Number under different Payment Banks forms different identities. _Avoid_: Account Number alone, Bank Code plus Account Number

**Withdrawal Recipient Change Log**: The append-only evidence created when Admin replaces a Withdrawal Transfer Recipient, retaining the reason, Admin identity, time, and complete before-and-after values. Changing a saved Withdrawal Account does not create this log. _Avoid_: Withdrawal Account Change Log, Withdrawal Bank Information Change, Bank Edit History

**Payment Bank**: A retained, enabled-or-disabled bank identity with one Bank Name and server-derived Payment Bank Symbol, independent of whether any Payment Provider currently supports it. Provider Bank Code mappings determine which Payment Providers support it; enabled compatible Payment Channels are ordered by Payment Channel Priority. New account bindings and Withdrawals require an enabled Payment Bank with at least one enabled compatible Payment Channel. Channel or mapping changes do not alter existing Withdrawal bank snapshots or Transfer Attempt snapshots. See [ADR-0034](../../docs/adr/0034-separate-payment-bank-identity-from-provider-routing-codes.md). _Avoid_: Withdrawal Bank, Payment Channel Bank, Bank Institution

**Withdrawal Amount Option**: A predefined amount a Customer may select when submitting a Withdrawal. Customers cannot enter an arbitrary amount, and each option must remain within the configured Withdrawal range.

**Withdrawal Fee**: The percentage-based charge calculated from the requested Withdrawal amount and rounded `HALF_UP` to a whole NGN amount. The fee and resulting net payout are fixed at submission.

**Withdrawal Submission Time Zone**: The Admin-configured IANA Time Zone ID used to evaluate the Withdrawal Submission Window and the Customer's daily Withdrawal limit, defaulting to `Africa/Lagos`. It is independent of the Work Schedule Time Zone and is never supplied by a Customer or Customer Session. _Avoid_: Customer Time Zone, Browser Time Zone, Server Time Zone

**Withdrawal Submission Window**: The optional weekly schedule that determines when a Customer may submit a Withdrawal, evaluated in the Withdrawal Submission Time Zone. The same configured Allowed Weekdays and daily time range drive backend enforcement and Mobile presentation; clearing the schedule removes the restriction. _Avoid_: Withdrawal Processing Window, Withdrawal Time Limit

**Daily Withdrawal Limit**: The current Admin-configured positive integer allowance governing new Withdrawals per Customer per natural calendar day in the Withdrawal Submission Time Zone, defaulting to one and attributed to submission date rather than payment date. A rejected Withdrawal or a finally failed Withdrawal whose held funds have been released no longer consumes that day's allowance; a Withdrawal awaiting another Transfer Attempt still does.

**Withdrawal Hold**: The full requested Withdrawal amount removed from Customer Balance when a pending Withdrawal is created. The non-final Withdrawal represents the held funds; approval and Transfer do not deduct them again.

**Withdrawal Release**: The one-time restoration of the full Withdrawal Hold when a Withdrawal reaches `REJECTED` or `TRANSFER_FAILED`. It atomically restores Customer Balance and appends a `WITHDRAWAL_RELEASE` ledger entry without increasing Customer Withdrawal Total. _Avoid_: Withdrawal Refund, Transfer Refund

**Withdrawal Completion**: The one-time business transition triggered by a verified successful Transfer Callback or Transfer Reconciliation. It completes the Payment Transaction, marks the Withdrawal paid, and increases Customer Withdrawal Total without allowing repeated effects. _Avoid_: Mark Paid, Payout Completion

### Compute Wallet

**Compute Wallet**: The Customer-owned wallet (算力钱包) funded from Customer Balance and earning daily returns that are credited back into the same wallet. “ai算力钱包” is the Mobile page-title alias for this same concept; other labels use 算力钱包. _Distinct from_: Customer Balance, Earning Balance.

**Compute Wallet Balance**: The current Platform Currency amount held in a Customer's Compute Wallet, including credited Compute Wallet earnings. _Distinct from_: Customer Balance, Earning Balance.

**Compute Earning Total**: The lifetime sum of earnings credited to a Customer's Compute Wallet, presented as 算力收益金额. Taking funds out of the wallet does not reduce this total. _Distinct from_: Compute Wallet Balance, Earning Balance.

**Compute Wallet Earning Tier**: One Admin-configured minimum balance and daily percentage for Compute Wallet earnings. The eligible tier with the greatest minimum balance not exceeding the Compute Wallet Settlement Balance supplies the rate for the entire balance. _Distinct from_: Referral Tier, Product Level.

**Compute Wallet Earning Rate**: The daily percentage supplied by the applicable Compute Wallet Earning Tier, or zero when no tier is eligible, including an empty tier configuration. It is independent of Earning Product rates and Customer Daily Earning Rate Override.

**Compute Wallet Settlement Date**: The calendar date in the Work Schedule Time Zone for which one Compute Wallet daily earning is due, beginning on the day after the Customer's first funding. Every calendar day participates, independently of Allowed Weekdays; delayed execution retains the original settlement date.

**Compute Wallet Settlement Balance**: The earning calculation base at the start of one Compute Wallet Settlement Date, consisting of net funds put in and taken out before that midnight plus earnings belonging to earlier settlement dates, including delayed earnings. It is distinct from the currently available Compute Wallet Balance; see [ADR-0048](../../docs/adr/0048-settle-compute-wallet-earnings-from-historical-balances.md).

**Compute Wallet Record**: One record of funds entering or leaving a Compute Wallet, or of earnings credited to it. It is distinct from evidence of the corresponding Customer Balance movement.

## Market

**Earning Product**: A purchasable Market offering with a Product Category, Product Level, period, principal amount, Daily Earning Rate, Managed Image, and enabled or disabled state. _Avoid_: Device, Device Plan, Investment Product

**Product Category**: The grouping that owns and organizes Earning Products. Its globally unique business identifier is the Product Category Code; an Earning Product has no independent code. _Avoid_: Product Type, Category Type

**Product Level**: The Earning Product's integer level within one Product Category. It is distinct from Referral Level. _Avoid_: VIP Level, Device Level

**Daily Earning Rate**: The percentage used to calculate one Work Date's earning from an order's principal amount. The result follows the Financial Amount Rule and has a `0.01` NGN minimum.

**Customer Daily Earning Rate Override**: An optional, Admin-managed Customer-level Daily Earning Rate from `0.01%` through `100.00%`, with at most two fractional digits, resolved whenever Complete Work generates an earning; it replaces every Earning Product's rate for that Customer, including existing orders, without changing previously generated earnings. An authorized Admin may set, replace, or clear it; only `null` means absent, each Earning Product's own rate then applies, and the Customer cannot edit it. _Avoid_: Customer Earning Ratio, Customer Product Rate

**Customer Earning Product Order**: The Customer's time-bounded purchase record for one Earning Product. Its principal remains in the order permanently; only generated Earning Balance can be transferred out. _Avoid_: Device Order, Investment Order

**Product Order Number**: The globally unique, immutable, server-generated display identity of a Customer Earning Product Order. It encodes no Customer, Product, or date semantics. _Avoid_: Transaction Number

**Customer Earning Product Ledger Entry**: An append-only record of one order-related `TRANSFER_IN`, `EARNING`, or `TRANSFER_OUT`. It retains immutable order, Customer, Product, and Product Level associations and remains distinct from the Customer Balance Ledger. _Avoid_: Device Fund Activity, Generic Transaction

**Earning Balance**: The cumulative earning amount belonging to an order that has not been transferred into Customer Balance. It excludes the order principal. _Avoid_: Wallet Balance, Withdrawal Balance

**Product Earnings Transfer**: The Customer operation that verifies Customer Payment Password and atomically moves a positive amount from one order's Earning Balance into Customer Balance with matching Customer Earning Product Ledger Entry and Customer Balance Ledger Entry evidence. It never returns or reduces the order principal. _Distinct from_: Withdrawal. _Avoid_: Principal Redemption

**Purchase**: The Customer operation that verifies Customer Payment Password, deducts the Earning Product amount from Customer Balance, creates a Customer Earning Product Order, and permanently grants Withdrawal Eligibility. _Avoid_: Join, Activate, Subscribe

**Complete Work**: The Customer operation that claims the current Work Date's earning for one in-progress order. It can succeed once per order and Work Date when the global Work Schedule permits it. _Avoid_: Start Device, Activate Plan, Daily Check-in

**Work Schedule Time Zone**: The Admin-configured IANA Time Zone ID used to evaluate Work Schedule availability and Work Date, calculate new order expiry, date Complete Work earnings, determine Compute Wallet Settlement Dates and their midnight boundaries, and display Lottery Round times in Mobile, defaulting to `Africa/Lagos`. It is independent of the Admin display time zone and the Withdrawal Submission Time Zone and is never supplied by a Customer or Customer Session. _Avoid_: Customer Time Zone, Browser Time Zone, Server Time Zone

**Work Date**: The calendar date in the Work Schedule Time Zone on which one Customer Earning Product Order can Complete Work at most once, with no rolling 24-hour interval between adjacent dates. A new earning requires its Work Date to be strictly later than the order's last earning date, so a Time Zone rollback cannot recreate an earlier earning. _Avoid_: UTC Date, Rolling 24-hour Window, Customer Local Work Date

**Work Schedule**: The single global Allowed Weekdays configuration, defaulting to Monday through Saturday, that permits Complete Work for each selected full calendar day from local midnight to the next local midnight in the Work Schedule Time Zone. Selecting all weekdays permits every day, while an empty set pauses all Complete Work; a disallowed date earns nothing, cannot be made up later, and still consumes the order's continuous period. _Avoid_: Product Work Schedule, Customer Work Schedule

**Used Product**: An Earning Product for which at least one Customer Earning Product Order has been successfully created. Use is permanent, prevents Product deletion, and makes its period, amount, and Daily Earning Rate immutable while name, image, and status remain editable.

**Product Order Status**: The lifecycle state of a Customer Earning Product Order: `IN_PROGRESS` while its earning period remains open and `EXPIRED` after that period ends. _Avoid_: Order Status

## Referrals

**Referral Tier**: A Customer's reward-rate tier, advanced by the number of Qualified Direct Referrals and used to calculate rewards on a direct referral's Deposits. The tiers are regular, gold, platinum, and diamond; regular has a zero Referral Tier Reward rate. _Avoid_: Referral Reward Tier, Membership Tier, Benefit Tier, Invitation Benefit Tier

**Referral Tier Progression**: The regular-to-gold-to-platinum-to-diamond advancement driven by Qualified Direct Referral count; an Admin manual tier change disables automatic progression. Automatic progression remains disabled until Admin enables it, immediately catches up to the highest eligible Referral Tier without downgrading an existing higher tier, and thereafter advances by at most one tier for each newly Qualified Direct Referral. _Avoid_: Automatic Tier by Default

**Managed Referral Tier**: One of the three Admin-maintained Referral Tiers: gold, platinum, or diamond. Regular is the Customer's implicit default and is not a managed tier record.

**Qualified Direct Referral**: An Ever-Deposited Customer whose first successful Collection Payment Sub-Transaction has applied the qualification belonging to its direct Referrer, contributing at most once to that Referrer's qualification count. _Avoid_: Ever-Deposited Customer, Qualified Customer

**Invitation Code**: A globally unique six-digit numeric code assigned to a Customer for registration binding. Leading zeroes are significant; `000000` is invalid. _Avoid_: Referral Code, Invite Token

**Invitation Code Immutability**: A Customer's Invitation Code is assigned at creation and cannot be changed through Customer or Admin workflows. Only an audited exceptional data repair may correct an invalid assignment.

**Referrer**: The immutable direct inviter of a Customer and the source of truth for direct invitation ownership. The three-level Referral Relationships are derived from it. _Avoid_: Parent Account

**Referral Relationship**: One derived ancestry record from an ancestor Customer to a referred Customer at exactly L1, L2, or L3. The ancestor/referred pair is unique and supports team and reward queries without recursive traversal.

**Team Customer**: A referred Customer viewed from one ancestor Customer's team. It is one Referral Relationship projection identified by the ancestor, referred Customer, and level. _Distinct from_: Customer Team

**Customer Team**: The aggregate of Team Customers owned by one Customer across L1, L2, and L3. _Distinct from_: Team Customer

**Customer Descendant**: A Customer reached by following one or more direct invitation relationships downward from a selected Customer, at any depth. The selected Customer is not their own descendant. _Distinct from_: Team Customer

**Customer Descendant Depth**: The number of direct invitation relationships between a selected Customer and one Customer Descendant. Direct referrals have depth 1; deeper descendants have successively greater depths, independently of the three Referral Level Reward levels. _Avoid_: Referral Tier

**Referral Level Reward**: A Deposit-funded reward independently calculated for the depositor's L1, L2, and L3 referrers using the configured rate for each relationship level. _Avoid_: Level Rebate, Level Commission

**Referral Tier Reward**: A Deposit-funded reward calculated only for the depositor's direct referrer using that referrer's current Referral Tier rate. _Avoid_: Tier Rebate, Benefit Reward

**Deposit Payment Application**: The atomic application of one new successful Collection Payment Sub-Transaction: it increases Paid Amount, Customer Balance, Customer Deposit Total, and Ledger evidence; settles Referral Rewards; conditionally applies Deposit Gift; and changes parent states only for INITIAL payment. The Sub-Transaction identity prevents repeated effects.

**Final Deposit**: A Deposit whose applied payments, qualification effects, Gift, and Referral Rewards are final in the current scope. Provider refund notifications are retained diagnostically but no Deposit refund or reversal workflow is currently applied.

**Platform-Funded Referral Reward**: A Referral Level Reward or Referral Tier Reward credited by the platform in addition to the depositor's Deposit Credit. It never reduces the depositor's principal, gift, or balance credit, and no separate platform-funds balance gates its settlement.

**Reward Settlement Order**: During each Deposit Payment Application, the system credits the payment, records first-payment qualification, upgrades the direct referrer's Referral Tier when a threshold is reached, and then calculates Referral Level Reward and Referral Tier Reward from that Sub-Transaction amount using the resulting current tier and latest committed rates.

**Referral Level Reward Rate**: One of the backend-owned Setting values that determines the L1, L2, or L3 rate for Referral Level Reward calculation.

## Lottery

**Lottery Round**: One period of the invitation-based Lottery, with an Admin-configured start time, draw time, and Lottery Prize Tiers; participation is available while its Activity Status is enabled and its Progress Status is `IN_PROGRESS`. Planned round intervals do not overlap; the scheduled draw time alone does not end participation. Entries belong only to their qualifying round and do not carry into another round.

**Lottery Round Code**: The unique, Admin-defined identifier displayed for a Lottery Round. It replaces a separate round name and is distinct from a Customer’s Lottery Number.

**Lottery Progress Status**: The scheduler-controlled lifecycle of a Lottery Round: `NOT_STARTED`, `IN_PROGRESS`, or `SETTLED`, with `SETTLED` meaning both ended and financially settled. Business eligibility follows this status; reaching a configured time does not independently change eligibility. Admin does not directly change this status; after re-enablement the scheduler catches up against the unchanged scheduled times. _Distinct from_: Lottery Activity Status.

**Lottery Activity Status**: The Admin-controlled `ENABLED` or `DISABLED` state of a Lottery Round, separate from its progress. Disablement pauses activity presentation, participation, progress transitions, and draw settlement while preserving existing records and without extending the scheduled times. _Distinct from_: Lottery Progress Status.

**Lottery Entry**: One automatic participation granted to the direct Referrer when a referred Customer's first successful Deposit occurs while the selected Lottery Round is enabled and `IN_PROGRESS`, regardless of registration time; each referred Customer contributes at most once across all rounds, and first Deposits during disablement are never backfilled or replaced by later repeat Deposits. Each entry immediately grants one Lottery Number without a separate claim or participation action, and retains its number and winning outcome after the round ends.

**Lottery Number**: A randomly generated six-character combination of uppercase letters and digits, containing at least one of each and unique within its Lottery Round across Customer entries and Virtual Lottery Winners. The round and number together identify participation and winning results; different rounds may use the same number. Already-issued numbers remain unchanged. Each Lottery Entry grants one number, and each number can win at most once in that round. _Distinct from_: Invitation Code. _Avoid_: Lottery Code, Draw Code.

**Lottery Prize Tier**: One of the ten prize levels, numbered first through tenth, belonging to a Lottery Round and carrying an independently configured Lottery Prize Slot count of at least one and a uniform reward amount per win. _Distinct from_: Referral Tier.

**Lottery Prize Slot**: One award place within a Lottery Prize Tier, occupied by one winning Lottery Number belonging to a Customer or Virtual Lottery Winner. Slot counts measure winning numbers rather than distinct Customers, so a Customer may occupy multiple slots within the same tier or across tiers. _Avoid_: Winning Customer Count, Winner Headcount.

**Lottery Winner**: An Admin-selected result occupying one Lottery Prize Slot and associating its winning Lottery Number with either the Customer holding that number in the same Lottery Round or a Virtual Lottery Winner. A Customer may win multiple times in the same or different tiers through different numbers.

**Virtual Lottery Winner**: An Admin-authored winner identified by a custom phone number rather than a registered Customer identity, with a system-generated Lottery Number occupying one Lottery Prize Slot. It creates neither an actual Lottery Entry nor a Customer Balance credit. _Distinct from_: Real Customer Classification. _Avoid_: Fake Customer, Non-real Customer.

**Lottery Draw**: The scheduled completion of an enabled Lottery Round that finalizes its Admin-selected winners, automatically credits Customer Lottery Rewards, and changes its progress to `SETTLED` with immutable winning results eligible for publication. It is not random winner selection or a Customer claim action; see [ADR-0045](../../docs/adr/0045-publish-admin-selected-lottery-results.md).

**Lottery Reward**: The Platform Currency amount awarded for a Customer's winning Lottery Number, equal to that Lottery Prize Tier's amount per win and automatically credited to Customer Balance during the Lottery Draw. Each winning number earns its own reward, so a Customer's multiple wins accumulate. _Distinct from_: Referral Level Reward, Referral Tier Reward, Company Reward.

**Published Lottery Results**: The winning results of the `SETTLED` Lottery Round with the latest scheduled draw time, displayed only while that selected round is enabled and using the same phone masking as Team Customers. Late settlement of an older round cannot replace a newer round, disablement hides the selected list without falling back to older rounds, and this single-round scope does not limit a Customer's own historical Lottery Entries.

**Virtual Lottery Entry Count**: The Admin-configured numeric addition to a Lottery Round's actual entry count for presentation. It is distinct from Virtual Lottery Winners and does not represent actual Customer participation.

**Displayed Lottery Entry Count**: The sum of a Lottery Round's actual Lottery Entries and its Virtual Lottery Entry Count. It counts participation occurrences rather than distinct Customers. _Avoid_: Participant Count, Lottery Customer Count.

## Customer Balance Ledger

**Customer Balance Movement**: One atomic positive or negative change to the authoritative Customer Balance snapshot, evidenced by exactly one immutable Customer Balance Ledger Entry.

**Customer Balance Ledger**: The append-only evidence of Customer Balance movements. Customer Balance remains authoritative rather than being reconstructed by replay; see [ADR-0032](../../docs/adr/0032-keep-customer-balance-as-a-snapshot-with-ledger-evidence.md).

**Customer Balance Ledger Entry**: One immutable piece of evidence for a Customer Balance movement, retaining its amount, direction, business type, Ledger Reference, and before-and-after balances.

**Ledger Reference**: The identity of the owning business record that caused a Customer Balance Ledger Entry. The entry type determines the referenced resource; idempotency belongs to that owning workflow rather than to a generic Ledger uniqueness rule. _Avoid_: Payment Transaction Number, Generic Source

**Deposit Ledger Entry**: An income entry linked by Ledger Reference to the owning Deposit. Every applied Collection Payment Sub-Transaction uses type `DEPOSIT`; the one-time Deposit Gift uses a separate type `DEPOSIT_GIFT` with the same Deposit reference.

**Referral Reward Ledger Entry**: An independent income entry for one Referral Level Reward or Referral Tier Reward, linked to the Deposit that caused it. The two programs are never merged into one ledger entry.

**Lottery Reward Ledger Entry**: An independent income entry for one Customer Lottery Reward, linked by Ledger Reference to the winning result that caused it. Different winning numbers belonging to the same Customer have separate reward evidence.
