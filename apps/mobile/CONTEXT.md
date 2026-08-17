# Mobile Application

The Mobile Application serves Customers independently of the administration system.

## Identity

**Customer**: A person identity that can use the Mobile Application. It is distinct from an Admin User and does not inherit administrator roles, navigation, or session contracts. _Avoid_: Mobile User, Admin User, End User, App User

**Customer Session**: The authenticated login state of a Customer. It is independent of an Admin Session and can be refreshed or revoked without changing the Customer identity.

**Customer Online Presence**: The Customer-level Redis indication that any Customer Session has called `GET /customer/user-info` within the previous 15 minutes. Each call renews the shared lifetime; one session's logout does not remove it, and active IP fields change only when presence was absent.

**Customer Access Baseline Role**: The mandatory built-in `customer` role retained by every active Customer. _Avoid_: Customer Admin Role, Mobile User Role

**Country Calling Code**: The international telephone prefix that qualifies a Customer's national phone number. Customer registration and login submit only the string codes `"1"` and `"234"`; interface language is independent of this value. _Avoid_: Area Code, Registration Market, Language Code

**Customer Phone Identity**: The unique pairing of `dialCode` and a national `phone`, used for registration and login. `phone` contains digits only for the national number and is validated and stored exactly as submitted; a Customer has no separate username or concatenated full-phone value. _Avoid_: Username, Full Phone String

**Phone Validation**: Backend validation that `dialCode` and `phone` contain only the permitted digits and lengths, without trimming or inferring a national numbering plan. Mobile limits selection to supported dialing codes but does not own the final validity decision.

**Customer Password Rule**: A Customer password is 8-64 characters, contains at least three of uppercase letters, lowercase letters, digits, and special characters, and contains no whitespace. It is stored with BCrypt and the same rule applies at registration and every password change. Customer self-service supports only authenticated current-password-to-new-password change; a successful change keeps existing Customer Sessions, and there is no forgotten-password recovery flow.

**Customer Payment Password**: One nullable six-digit ASCII credential owned by a Customer and shared by every protected finance operation. Initial setup requires only a new value; later changes require the current value. Five consecutive failures across all verification scenarios lock it for 30 minutes, while successful verification or an Admin reset clears the shared failure and lock state. Admin reset returns it to the unset state and never chooses a replacement. _Avoid_: Withdrawal Account Payment Password, Withdrawal PIN

**Customer Profile**: The Customer-maintained `nickname`, `avatar`, and optional `email`. It excludes Customer Phone Identity, Invitation Code, Referral Relationships, Referral Tier, Customer Account Status, financial values, and login password.

**Customer Account Status**: The enabled or disabled access state of a Customer. Disabled status revokes Customer Sessions and blocks login, refresh, and Customer-initiated operations, but does not delete the identity, cancel existing financial records, remove Referral Relationships, suppress passive Referral Rewards, pause Qualified Direct Referral counting, or pause automatic Referral Tier Progression. Re-enabling requires a new login. A financial restriction is a distinct concern. _Avoid_: Reward Status, Financial Freeze

## Finance

**Platform Currency**: The single currency used for all Customer balances and financial records. The current Platform Currency is Nigerian naira (`NGN`) for every Customer, independent of Country Calling Code.

**Financial Amount Rule**: Every Platform Currency amount has exactly two fractional digits and uses `HALF_UP` rounding for calculated values. Financial amounts are fixed-point values, not binary floating-point values.

**Deposit**: A Customer's request to add funds, including its pending, paid, or cancelled lifecycle. A Deposit is funded by a successful Collection. The Chinese product label remains “充值”. _Avoid_: Recharge, Top Up, Collection

**Collection**: The Provider-facing operation that receives external funds for a Deposit through a Payment Channel and is carried by a Payment Transaction. It is distinct from the Deposit business record. _Avoid_: Deposit, Provider Payment, Pay-in

**Collection Initiation**: Submission of a new Collection request to the Provider. It does not mean that external funds have been received. _Avoid_: Collect, Pay, Create Payment

**Collection Initiation Result**: The synchronous, validated creation result containing Checkout URL and Provider Transaction Number. It exists only when the Provider confirms that the Collection order was created; failed or uncertain initiation closes the local transaction, while a late verified success callback may still complete it. _Avoid_: Collection Status, Collection Success, Payment Result

**Collection Description**: The deterministic Provider-facing value `Deposit {transactionNo}` generated by the Deposit boundary. NekPay transmits it as required `goods_name`; it does not imply that a Deposit represents a product. _Avoid_: Goods Name, Product Name, Subject, Customer Input

**Collection Amount**: The amount requested from the Customer by Collection Initiation. It equals Deposit Principal and excludes Deposit Gift and Deposit Credit.

**Collected Amount**: The amount that a Collection Callback reports the Provider actually received. It is distinct from the Collection Amount originally requested. _Avoid_: Actual Amount, Paid Amount

**Collection Outcome**: The Provider-reported business result of a Collection. The current NekPay callback supports only `SUCCEEDED`; no unobserved failure value is predeclared. It is distinct from Novum's Callback Processing Result and Payment Transaction Status.

**Checkout URL**: The Provider URL returned by Collection Initiation and opened by the Customer to complete payment. It is distinct from the Collection Redirect URL. _Avoid_: Pay URL, Payment URL, Redirect URL

**Payment Channel**: One enabled-or-disabled Payment Provider merchant integration configuration that supports both Collection and Transfer through separate operation credentials and endpoints. It is identified by its immutable Payment Provider and Provider Channel Code; runtime records are disabled rather than deleted. Mutable merchant credentials, endpoints, and title affect only newly created Payment Transactions, while initiated operations continue from their immutable Payment Channel Snapshots. _Avoid_: Deposit Channel

**Payment Channel Title**: The single human-readable name of a Payment Channel used by both Customer and Admin views. A Payment Channel has no separate internal name. _Avoid_: Display Name, Internal Name, Channel Name

**Payment Provider**: The stable protocol identity that selects the deployed Payment Channel Strategy and qualifies Provider Channel Codes. The currently supported value is `nekpay`, displayed as NekPay. _Avoid_: Payment Channel Type, Channel Type, Provider Display Name

**Provider Channel Code**: The code assigned by a Payment Provider to a Payment Channel and shared by its Payment Bank entries; for NekPay it corresponds to `pay_type`. Together with Payment Provider it identifies a Payment Channel. _Avoid_: Provider Code, Payment Channel Code, Channel Code

**Bank Code**: The Payment Provider's bank-routing code held only by a Payment Bank and submitted for a Transfer. It is distinct from Provider Channel Code.

**Bank Name**: The human-readable bank name of a Payment Bank. A Payment Transaction or Withdrawal snapshot qualifies it as `bankName` to distinguish it from other names.

**Merchant ID**: The Provider-assigned merchant identity shared by a Payment Channel's Collection and Transfer operations. For NekPay it is transmitted as `mch_id`. _Avoid_: Merchant Account, Merchant Code

**Collection Endpoint**: The Provider API address to which a Payment Channel submits Collection requests. _Avoid_: Collection Gateway, Deposit Gateway

**Collection Secret**: The Payment Channel credential used only to sign and verify Collection protocol messages. _Avoid_: Collection Key, Deposit Secret

**Transfer Endpoint**: The Provider API address to which a Payment Channel submits Transfer requests. _Avoid_: Transfer Gateway, Payout Gateway

**Transfer Secret**: The Payment Channel credential used only to sign and verify Transfer protocol messages. _Avoid_: Transfer Key, Payout Secret

**Payment Channel Snapshot**: The immutable Payment Channel display and execution configuration copied into a Payment Transaction at creation. Its `endpoint` and `secret` contain only the values selected by Payment Operation: Collection copies Collection configuration, while Transfer copies Transfer configuration. Collection, Transfer, their respective callbacks, and history use this snapshot rather than the channel's later state. _Avoid_: Deposit Channel Snapshot, Operation Endpoint, Operation Secret

**Deposit Amount Option**: A predefined amount a Customer must select when initiating a Deposit, with its associated gift amount. The selected amount and gift are snapshotted into the Deposit and do not change with later option administration.

**Deposit Principal**: The amount the Customer successfully pays through the Payment Channel. It is the base for Referral Level Rewards and Referral Tier Rewards and excludes any Deposit Gift.

**Deposit Credit**: The total amount added to the Customer's balance for a paid Deposit, consisting of the Deposit Principal plus any applicable Deposit Gift.

**Customer Deposit Total**: The cumulative Deposit Principal of a Customer's paid Deposits, stored as `depositTotal`. It excludes Deposit Gift, Registration Gift, Referral Rewards, and every other balance movement, and never decreases while completed Deposits remain final.

**Registration Gift**: A one-time income credited to a newly registered Customer from the configured Setting. It is recorded as its own ledger type and exists only when the registration transaction commits.

**Payment Transaction**: The shared Provider-facing transaction that carries either a Collection for a Deposit or a Transfer for a Withdrawal through a Payment Channel. Each Deposit has at most one `COLLECTION` Payment Transaction and each Withdrawal has at most one `TRANSFER` Payment Transaction; no separate Transfer Attempt exists. It is distinct from both business records. _Avoid_: Deposit Transaction, Withdrawal Transaction, Recharge Transaction, Transfer Attempt

**Payment Transaction Amount**: The operation-dependent amount stored as `amount` on a Payment Transaction. For `COLLECTION`, it snapshots the Collection Amount; for `TRANSFER`, it snapshots the Transfer Amount. _Avoid_: Trade Amount, Provider Amount

**Payment Transaction ID**: The database identity of a Payment Transaction. It is distinct from the Payment Transaction Number sent through Provider protocols.

**Payment Transaction Number**: The globally unique, immutable merchant transaction reference generated by Novum for a Payment Transaction. A Collection sends it as NekPay `mch_order_no`, while a Transfer sends it as `mch_transferId`. Repeated initiation always reuses it: Novum provides local idempotency, while the Provider rejects the duplicate reference as a second line of defense; a duplicate-reference response is not a final Provider outcome. _Avoid_: Transaction ID, Txn ID

**Payment Transaction Type**: The business-resource classification of a Payment Transaction: `DEPOSIT` or `WITHDRAWAL`. Together with Reference ID it identifies the owning business record and is distinct from Payment Operation. _Avoid_: Payment Operation, Provider Type

**Payment Transaction Reference**: The polymorphic pairing of Payment Transaction Type and `refId` that identifies one Deposit or Withdrawal. The pair is unique, so one business record has at most one Payment Transaction. _Avoid_: Deposit ID column, Withdrawal ID column

**Provider Transaction Number**: The Provider-assigned reference for a Payment Transaction. NekPay returns it as `orderNo` for Collection and `tradeNo` for Transfer. _Avoid_: Payment Transaction Number

**Initiated At**: The UTC instant, truncated to whole seconds at creation, at which Novum initiates a Payment Transaction with the Provider. NekPay formats it as `order_date` for Collection and `apply_date` for Transfer; echoed Provider values must resolve to the same instant. _Avoid_: Order Date, Apply Date, Requested At

**Payment Operation**: The Provider operation carried by a Payment Transaction: `COLLECTION` receives funds for a Deposit, while `TRANSFER` sends funds for a Withdrawal. It is distinct from Payment Provider and Payment Transaction Type. _Avoid_: Business Type, Provider Type

**Payment Transaction Status**: The shared Provider-transaction lifecycle state: `IN_PROGRESS` has no final Provider outcome, `COMPLETED` has applied final success, `FAILED` has conclusively established failure or rejection, and Collection-only `CLOSED` prevents local continuation while still accepting a late successful callback. It is independent from Deposit Status and Withdrawal Status; those business states determine whether an `IN_PROGRESS` Transfer may still be dispatched. _Avoid_: Pending, Processing, Succeeded

**Collection Redirect URL**: The Mobile destination to which the Provider redirects the Customer after Checkout. Mobile supplies it for a Deposit request, subject to the backend's configured Mobile-origin boundary. _Avoid_: Payment Redirect URL, Return URL, Callback URL

**Collection Callback**: The asynchronous Provider notification reporting a Collection result. It is handled independently from a Transfer Callback. _Avoid_: Payment Callback, Deposit Callback, Pay-in Callback

**Collection Callback URL**: The backend-generated endpoint through which the Provider sends a Collection Callback. It is distinct from the Customer browser's Collection Redirect URL. _Avoid_: Payment Callback URL, Return URL

**Transfer Callback**: The asynchronous Provider notification reporting a Transfer result. It is handled independently from a Collection Callback. _Avoid_: Payment Callback, Withdrawal Callback, Payout Callback

**Transfer Callback URL**: The backend-generated endpoint through which the Provider sends a Transfer Callback. _Avoid_: Payment Callback URL, Return URL

**Callback Processing Result**: The business Processor result after a Strategy has already parsed and verified a Collection Callback or Transfer Callback: `APPLIED`, `DUPLICATE`, or `OUTCOME_CONFLICT`. Verification failures are Provider Callback Log results rather than Processor results, and local exceptions propagate for rollback. It does not describe the Provider transaction outcome. _Avoid_: Payment Callback Result, Callback Outcome, Verification Result

**Callback Acknowledgement**: The Provider-protocol HTTP response written after Novum processes a Collection Callback or Transfer Callback. It is not persisted and is distinct from Callback Processing Result; NekPay recognizes lowercase plain-text `success`. _Avoid_: Callback Response, Ack Result

**Withdrawal**: A Customer's request to remove funds from their balance through a Withdrawal Account, including its review and final lifecycle. A Withdrawal is fulfilled by a successful Transfer. The Chinese product label remains “提现”. _Avoid_: Cash Out, Transfer

**Withdrawal Transferring**: The `TRANSFERRING` Withdrawal Status entered after a Transfer has been initiated and before its final successful callback completes the Withdrawal. Provider acceptance of the initiation is not payment completion. _Avoid_: Processing, Paid, Transfer Success

**Withdrawal Transfer Failed**: The final `TRANSFER_FAILED` Withdrawal Status used when the Provider conclusively reports or reconciliation conclusively establishes that its Transfer failed or was rejected. It releases the Withdrawal Hold and cannot later become `PAID`; a contradictory later Provider notification requires manual incident handling. It is distinct from Admin review rejection and from an uncertain initiation response. _Avoid_: Error, Exception, Rejected

**Transfer**: The Provider-facing operation that sends funds for a Withdrawal to its bank account through a Payment Channel and is carried by a Payment Transaction whose Payment Operation is `TRANSFER`. It is distinct from the Withdrawal business record. _Avoid_: Withdrawal, Provider Payment, Pay-out

**Transfer Initiation**: Submission of a new Transfer request to the Provider. It does not mean that funds have reached the bank account. _Avoid_: Payout, Pay, Mark Paid

**Transfer Initiation Status**: The synchronous submission status returned by Payment Channel Strategy: `ACCEPTED` means the Provider acknowledged the request, while `UNCERTAIN` means the request may have reached the Provider but its acceptance is unknown. Neither is a final Transfer Outcome. _Avoid_: Transfer Status, Transfer Success, Transfer Failure

**Transfer Description**: The deterministic Provider-facing value `Withdrawal {transactionNo}` generated by the Withdrawal boundary. NekPay transmits it as signed `remark`; it is distinct from the internal Withdrawal Remark. _Avoid_: Admin Remark, Withdrawal Remark, Customer Input

**Transfer Amount**: The amount sent to the Transfer Recipient. It equals Withdrawal Net Amount and excludes Withdrawal Fee and the original requested Withdrawal amount.

**Transfer Outcome**: The Provider-reported business result of a Transfer: `SUCCEEDED` or `FAILED`. NekPay failure and rejection both map to `FAILED`. It is distinct from Novum's Callback Processing Result and Payment Transaction Status.

**Transfer Recipient**: The bank-account destination of a Transfer, consisting of Bank Code, Account Holder, and Account Number. It is a Provider request value rather than a Withdrawal Account resource. _Avoid_: Transfer Beneficiary, Receiver

**Withdrawal Account**: One of a Customer's saved cardholder, bank, and account-number combinations used to submit a Withdrawal. It contains no payment-password field or hash; protected operations verify the owning Customer's shared Customer Payment Password. Deleting one releases its Bank Account Identity; a later binding is a new Withdrawal Account rather than restoration of the deleted one.

**Bank Account Identity**: The pairing of a Payment Bank ID and a country-neutral Account Number, globally unique among active Withdrawal Accounts. The same Account Number under different Payment Bank routes forms different identities; deletion releases one identity for an independent binding by any Customer. _Avoid_: Account Number alone, Bank Code plus Account Number

**Payment Bank**: An enabled-or-disabled bank-routing configuration available for Transfer through the Payment Channel identified by its Payment Provider and Provider Channel Code. Its own identity is Payment Bank ID, while its Provider, Provider Channel Code, and Bank Code form an immutable routing identity. Runtime records are disabled rather than deleted; disablement blocks new account bindings and Withdrawal submissions but does not affect a Withdrawal whose routing facts were already snapshotted. The same real-world bank may have multiple Payment Bank records under different Payment Channels. _Avoid_: Withdrawal Bank, Bank Institution

**Withdrawal Amount Option**: A predefined amount a Customer may select when submitting a Withdrawal. Customers cannot enter an arbitrary amount, and each option must remain within the configured Withdrawal range.

**Withdrawal Fee**: The percentage-based charge calculated from the requested Withdrawal amount. Its calculated amount and resulting net payout are fixed in the Withdrawal at submission.

**Withdrawal Processing Window**: The daily time range Mobile shows to tell Customers when Withdrawals are processed. It is not a submission window; Customers may submit a Withdrawal at any time. _Avoid_: Withdrawal Time Limit, Submission Window

**Withdrawal Hold**: The full requested Withdrawal amount removed from available balance when a pending Withdrawal is created. The non-final Withdrawal represents the held funds; approval and Transfer do not deduct them again.

**Withdrawal Release**: The one-time restoration of the full Withdrawal Hold when a Withdrawal reaches `REJECTED` or `TRANSFER_FAILED`. It atomically restores available balance and appends a `WITHDRAWAL_RELEASE` ledger entry without increasing Customer Withdrawal Total. _Avoid_: Withdrawal Refund, Transfer Refund

**Customer Withdrawal**: The persisted Withdrawal request that Admin may reject from `PENDING` or `APPROVED`, but never directly from `TRANSFERRING`. Once Transfer begins, it ends at either `PAID` or `TRANSFER_FAILED`; an Admin may confirm the latter only after external reconciliation conclusively establishes failure or rejection. `REJECTED`, `PAID`, and `TRANSFER_FAILED` are final, and every Withdrawal must eventually reach one of them. A final Withdrawal cannot initiate another Transfer; Customers cannot cancel it and must create a new Withdrawal after any released hold.

**Withdrawal Completion**: The one-time business transition triggered by a verified successful Transfer Callback that completes the Payment Transaction and marks its Withdrawal paid. Repeated completion cannot apply its effects again. _Avoid_: Mark Paid, Payout Completion

**Withdrawal Account Snapshot**: The immutable Payment Provider, Provider Channel Code, Bank Code, Bank Name, Account Holder, and Account Number copied by the backend into a Withdrawal when it is submitted. The Withdrawal has no Payment Bank ID or durable Withdrawal Account reference; later account or Payment Bank changes do not alter it.

## Market

**Earning Product**: A purchasable Market offering with a Product Category, Product Level, period, principal amount, Daily Earning Rate, Managed Image, and enabled or disabled state. Code and page identifiers use `product`. _Avoid_: Device, Device Plan, Investment Product

**Product Category**: The grouping that owns and organizes Earning Products. Its globally unique business identifier is the Product Category Code; an Earning Product has no independent code. _Avoid_: Product Type, Category Type

**Product Level**: The Earning Product's integer level within one Product Category. It is distinct from Referral Level. _Avoid_: VIP Level, Device Level

**Daily Earning Rate**: The percentage used to calculate one Work Date's earning from an order's principal amount. The result follows the Financial Amount Rule and has a `0.01` NGN minimum.

**Customer Earning Product Order**: The Customer's time-bounded purchase record for one Earning Product. Its principal remains in the order permanently; only generated Earning Balance can be transferred out. _Avoid_: Device Order, Investment Order

**Product Order Number**: The globally unique, immutable, server-generated display identity of a Customer Earning Product Order. Code uses `orderNo`; it encodes no Customer, Product, or date semantics. _Avoid_: Transaction Number

**Customer Earning Product Ledger Entry**: An append-only record of one order-related `TRANSFER_IN`, `EARNING`, or `TRANSFER_OUT`. It retains immutable order, Customer, Product, and Product Level associations and remains distinct from the Customer Balance Ledger. _Avoid_: Device Fund Activity, Generic Transaction

**Earning Balance**: The cumulative earning amount belonging to an order that has not been transferred into the Customer's available balance. It excludes the order principal. _Avoid_: Wallet Balance, Withdrawal Balance

**Purchase**: The Customer operation that verifies Customer Payment Password, deducts the Earning Product amount from available balance, and creates a Customer Earning Product Order. Code and API operation names use `purchase`. _Avoid_: Join, Activate, Subscribe

**Complete Work**: The Customer operation that claims the current UTC Work Date's earning for one in-progress order. It can succeed once per order and Work Date; code and API operation names use `completeWork`, while the page may label it “开始工作”. _Avoid_: Start Device, Activate Plan, Daily Check-in

**Work Date**: The UTC calendar date on which one Customer Earning Product Order can complete work at most once. Customer-local timezones do not change this boundary. _Avoid_: Rolling 24-hour Window, Local Work Date

**Used Product**: An Earning Product for which at least one Customer Earning Product Order has been successfully created. Use is permanent, prevents Product deletion, and makes its period, amount, and Daily Earning Rate immutable while name, image, and status remain editable.

**Order Status**: The derived lifecycle state of a Customer Earning Product Order: `IN_PROGRESS` before `endTime`, and `EXPIRED` at or after `endTime`. `endTime` is authoritative; status is not independently persisted.

## Referrals

**Referral Tier**: A Customer's reward-rate tier, advanced by the number of Qualified Direct Referrals and used to calculate rewards on a direct referral's Deposits. The tiers are regular, gold, platinum, and diamond; regular has a zero Referral Tier Reward rate. _Avoid_: Referral Reward Tier, Membership Tier, Benefit Tier, Invitation Benefit Tier

**Referral Tier Progression**: An ascending progression from regular to gold to platinum to diamond. Each newly qualified direct referral increases the count by one and can advance the Customer by at most one tier.

**Managed Referral Tier**: One of the three Admin-maintained Referral Tiers: gold, platinum, or diamond. Regular is the Customer's implicit default and is not a managed tier record.

**Qualified Direct Referral**: A directly referred Customer whose first successful Deposit, at any amount, has completed. Each Customer contributes at most once to the direct inviter's qualification count. A completed Deposit is final in the current scope.

**Invitation Code**: A globally unique six-digit numeric code assigned to a Customer for registration binding. Leading zeroes are significant; `000000` is invalid. _Avoid_: Referral Code, Invite Token

**Invitation Code Immutability**: A Customer's Invitation Code is assigned at creation and cannot be changed through Customer or Admin workflows. Only an audited exceptional data repair may correct an invalid assignment.

**Referrer**: The immutable direct inviter of a Customer, stored as `referrerId`. It is the sole source of truth for direct invitation ownership; the three-level relationship records are derived from it. _Avoid_: `pid`, Parent Account

**Referral Relationship**: One derived ancestry record from an ancestor Customer to a referred Customer at exactly L1, L2, or L3. The ancestor/referred pair is unique and supports team and reward queries without recursive traversal.

**Team Customer**: A referred Customer viewed from one ancestor Customer's team. It is one `Referral Relationship` projection identified by the ancestor, referred Customer, and level, and is used for team-customer pagination. _Avoid_: Customer Team

**Customer Team**: The aggregate of Team Customers owned by one Customer across L1, L2, and L3. It is the Customer-facing team resource, rather than one individual Team Customer relationship. _Avoid_: Team Customer

**Referral Level Reward**: A Deposit-funded reward independently calculated for the depositor's L1, L2, and L3 referrers using the configured rate for each relationship level. _Avoid_: Level Rebate, Level Commission

**Referral Tier Reward**: A Deposit-funded reward calculated only for the depositor's direct referrer using that referrer's current Referral Tier rate. _Avoid_: Tier Rebate, Benefit Reward

**Deposit Completion**: The one-time atomic transition, initiated by a validated provider callback or Admin Deposit Completion, that marks the Payment Transaction completed and the Deposit paid, credits the Customer balance, records the balance ledger, applies both Referral Reward programs, and evaluates first-Deposit qualification. Repeated completion attempts cannot perform these effects again.

**Final Deposit**: A completed Deposit whose funds, qualification effects, and Referral Rewards are final. The current scope has no Deposit refund or reversal workflow.

**Customer Balance Ledger**: The append-only record of Customer balance movements. Entries can never be updated or deleted; every balance change atomically creates a new entry.

**Ledger Reference**: The identity of the business record that caused a Customer Balance Ledger Entry. The entry type determines what resource the reference identifies, and the same type and reference can affect one Customer only once. _Avoid_: Generic Source

**Deposit Ledger Entry**: An income entry linked to a Payment Transaction. Deposit Principal uses type `DEPOSIT`; a nonzero Deposit Gift uses a separate type `DEPOSIT_GIFT`.

**Referral Reward Ledger Entry**: An independent income entry for one Referral Level Reward or Referral Tier Reward, linked to the Payment Transaction that caused it. The two programs are never merged into one ledger entry.

**Platform-Funded Referral Reward**: A Referral Level Reward or Referral Tier Reward credited by the platform in addition to the depositor's Deposit Credit. It never reduces the depositor's principal, gift, or balance credit, and no separate platform-funds balance gates its settlement.

**Reward Settlement Order**: During Deposit Completion, the system credits the Deposit, records first-Deposit qualification, upgrades the direct referrer's Referral Tier when a threshold is reached, and then calculates the Referral Level Reward and Referral Tier Reward using the resulting current tier and the latest committed reward-rate configuration read by that completion transaction.

**Referral Level Reward Rate**: One of the backend-owned Setting values that determines the L1, L2, or L3 rate for Referral Level Reward calculation. Mobile consumes displayed configuration through APIs and does not own the setting key.
