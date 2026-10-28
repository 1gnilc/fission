# Admin System

The Admin System is the operator-facing surface for identity and access, editorial content, Customers, finance, market resources, and runtime Settings. The Server remains authoritative for permissions and business invariants.

## Administrators

**Admin User**: A person identity that can sign in to the administration system and owns mutable profile data. Each Admin User has a corresponding RBAC subject. _Avoid_: User, backend user

**Current Admin User**: The Admin User represented by the active administrator session. Self-service operations always derive their target from this identity.

**Admin Credentials**: The username and password used to prove an Admin User's identity. Credentials are not the session or tokens issued after authentication.

**Admin Session**: The authenticated login state of an Admin User. It can be refreshed or revoked independently of the user's profile.

**Current Admin Self-Service**: The ability of the Current Admin User to read or update their own profile and password without selecting another Admin User.

**Admin User Administration**: Management of a selected Admin User's account data and role assignments. It is distinct from Current Admin Self-Service and cannot disable or delete the current operator.

**Default Admin Baseline**: The recoverable bootstrap Admin User, RBAC subject, baseline role, and mandatory binding required after system initialization. Recovery preserves operator-managed profile and credential data.

## Roles And Resources

**Admin Access Baseline Role**: The mandatory built-in `admin` role retained by every Admin User. It provides self-service and basic administration-shell access; specialized roles add management capabilities.

**Administration Module**: A bounded Admin-managed resource or complete workflow that forms one useful unit of responsibility. It is broader than an individual operation and narrower than a job or a bundle of unrelated business domains. _Avoid_: Endpoint Capability, Job Function

**Management Role**: A role that grants one Administration Module or one confirmed separation-of-duty subset beyond the Admin Access Baseline Role. Built-in Management Roles provide the common capability catalog, while Custom Roles support environment-specific combinations. Management Roles describe what an Admin User may do rather than a job, person, or primary user type; they are independently assignable and do not become part of baseline sign-in access. _Also_: Capability Role. _Avoid_: Job Role, Primary Role, Action Role

**Custom Role**: An operator-owned role for an environment-specific access combination that is not part of the common built-in Management Role catalog. It describes reusable access rather than one named Admin User and is not system-maintained. _Avoid_: Personal Role, User-Specific Role

**Built-in Role**: A role whose identity, permissions, and menus are maintained by the system. It may be assigned according to its rules but cannot be redefined or deleted through administration.

**Built-in RBAC Resource**: A role, permission, or menu whose built-in status is intrinsic and system-maintained. Assignment does not make an ordinary resource built in.

**RBAC Manager**: The built-in `rbac:manager` role that may administer Admin Users, roles, permissions, menus, and their assignments.

**I18n Manager**: The built-in `i18n:manager` role that may query and maintain dynamic internationalization messages across categories.

## Navigation

**Current Admin Navigation Route Tree**: The enabled, reachable navigation hierarchy available to the Current Admin User. It excludes orphaned nodes and directories without a usable navigation descendant.

**Menu Hierarchy**: An acyclic tree of root menus and non-root menus with exactly one parent. Parent and child types constrain which relationships are valid.

**Menu Type**: The immutable classification that defines a menu's hierarchy and runtime behavior. Changing type creates a new menu identity rather than mutating the existing one.

**Menu Authorization Closure**: A role's valid menu grants plus every ancestor required to connect those menus to the root. Disabled menus may remain granted even while absent from navigation.

**Menu Disablement**: Temporary exclusion of a menu and its descendants from navigation without removing existing grants.

**Menu Subtree Removal**: Removal of a menu, all descendants, and their role-menu grants as one operation.

**Button Menu**: A leaf menu representing a frontend action. Its access code controls action visibility but is never a substitute for backend permission enforcement.

## Dynamic Internationalization

**I18n Message Administration**: Cross-category management of dynamic internationalization messages. Messages provide display text and do not own resources that reference them.

**Message Key**: The immutable, globally unique identity of one dynamic message across locales and categories.

**I18n Message Category**: A required, mutable grouping that controls administration filters and runtime bundle scope. Category is not part of message identity.

**I18n Fallback Locale**: The locale used when the active locale has no message text. The fallback is `en-US`, whose value is required for every dynamic message.

## Editorial Content Administration

**About Us Content Administration**: The Admin capability to read and update the singleton About Us Content body. It provides no create, delete, enable, disable, or version operation.

**Announcement Recipient Search**: The bounded national-phone-prefix lookup used to add Customers to a Targeted Announcement without enumerating the Customer population; each result is qualified by Country Calling Code. It is authorized independently from Customer Administration, retains Customer ID only as the recipient identity, exposes Country Calling Code and phone only, and does not use Customer Account Status. _Avoid_: Customer List, User Picker

## Customer Finance

**Pending Work**: A transient count of Admin-actionable business records, queried only after the Current Admin Navigation Route Tree is ready and presented through the owning menu's Badge. It is not a durable task queue or notification, and an Admin User without that menu does not query its count. _Avoid_: Work Queue, Notification Count

**Pending Withdrawal**: A Withdrawal counted as Pending Work while its Withdrawal Status is `PENDING`, `APPROVED`, `TRANSFER_INITIATING`, `TRANSFERRING`, or `TRANSFER_RETRY_PENDING`. The count does not claim, lock, or transition a Withdrawal. _Avoid_: Unpaid Withdrawal, Failed Withdrawal

**Batch Withdrawal Processing**: An Admin operation that applies approval, rejection, or initiation of a new Transfer Attempt independently to selected Withdrawals. Each Withdrawal retains its own result and committed effects; a business failure for one does not prevent processing the remaining selection. Transfer selection requires a current enabled compatible Payment Channel. Confirmation rechecks selected Withdrawals and skips those without a channel. A channel-query failure leaves that Withdrawal unexecuted. Skipping or leaving a Withdrawal unexecuted does not change its Withdrawal Status or release its Withdrawal Hold.

### Settings

**Setting Administration**: Admin management of the fixed runtime business rules through Registration, Withdrawal, Payment, Referral Level Reward, Work Schedule, and Customer Support groups. Compute Wallet administration is independently owned; neither surface exposes arbitrary key/value creation or deletion. _Avoid_: Generic Setting CRUD

### Compute Wallet Administration

**Compute Wallet Setting Administration**: The independently assignable Compute Wallet capability to manage global Earning Tiers, including adding, editing, and removing their minimum balances and daily percentages. Canonical tier terminology belongs to the [Customer Platform](../mobile/CONTEXT.md#compute-wallet), independently of Customer-level Earning Product rate overrides.

**Compute Wallet Record Viewing**: The independently assignable, read-only Admin capability to query Customers' Compute Wallet funding, funds taken out, and earning records. It does not grant financial adjustments, manual settlement, or Setting changes; canonical wallet terms belong to the [Customer Platform](../mobile/CONTEXT.md#compute-wallet).

**Setting Log**: The historical record of one Admin change to a Setting, including independently owned Compute Wallet rules, retaining its previous value, new value, Admin identity, and creation time.

### Payments And Providers

**Withdrawal Remark**: An internal Admin note attached to a Withdrawal. It is never sent to the Payment Provider as a Transfer Description. _Avoid_: Admin Remark, Transfer Remark

**Transfer Reconciliation**: A single-Withdrawal Admin operation used when an active Transfer Attempt lacks a conclusive callback. After external verification, Admin may confirm acknowledgement, success, or failure with a required reason; final outcomes retain the Admin audit, while Provider Order Query is optional evidence rather than a prerequisite. _Avoid_: Mark Paid, Batch Paid, Manual Callback

**Provider Order Query**: An Admin-triggered, read-only verification of one Collection or Transfer Payment Transaction against its snapshotted Payment Provider. It supplies optional evidence and is not Transfer Reconciliation or automatic status synchronization. _Avoid_: Reconciliation, Manual Callback, Automatic Status Sync

**Mch Balance Query**: An Admin-triggered query of the Provider balance associated with one Payment Channel's Merchant ID. It is never executed automatically while loading a list and does not inspect a Customer Balance. _Avoid_: Customer Balance Query, Automatic Channel Health Check

**Payment Channel Available Balance**: The nullable, potentially stale operational snapshot saved from the latest successful Mch Balance Query. It assists Admin channel selection but does not filter channels, reject Transfers, or establish Provider availability. _Avoid_: Customer Available Balance, Transfer Limit, Channel Health

**Admin Deposit Completion**: An Admin financial operation that records one INITIAL successful Payment Sub-Transaction with an explicit actual amount through the same Deposit Payment Application used after a validated Provider callback. It is not a Provider Callback Delivery. _Avoid_: Manual Callback, Callback Repair

**Provider Callback Log**: The append-only diagnostic record of one Provider HTTP callback delivery for a Payment Transaction. Its Payment Operation distinguishes a Collection Callback from a Transfer Callback; each delivery is independent, while Admin Deposit Completion never creates one. _Avoid_: Payment Callback Log

**Provider Callback Log Result**: The diagnostic classification of one logged delivery: `APPLIED`, `RECORDED`, `DUPLICATE`, `INVALID`, `CONFLICT`, or `PROCESSING_FAILED`. _Distinct from_: Payment Sub-Transaction Outcome. _Avoid_: Provider Outcome

**Callback Payload**: The Provider input used to parse and verify one callback delivery and retained as diagnostic evidence by its Provider Callback Log. It is not necessarily an HTTP request body. _Avoid_: Raw Body

**Payment Bank Import**: The atomic Admin batch operation for one Payment Provider, with Normal and Overwrite modes. Normal Import adds mappings; Overwrite Import replaces the Provider’s entire mapping set with a nonempty complete list while retaining Payment Bank identities and other Providers’ mappings. Each row derives a Payment Bank Symbol from its submitted Bank Name; a new Symbol creates an enabled Payment Bank and its Provider Bank Code, while an existing Symbol retains the current Bank Name and enabled state and adds the missing Provider Bank Code. In Normal Import, identical mappings remain unchanged and conflicting mappings reject the whole batch, and no row is matched by a Provider Bank Code from another Provider. _Avoid_: Partial Payment Bank Import, Bank Name Normalization, Batch Enable

**Provider Bank Code Administration**: Admin management of the Payment Provider-scoped routing codes owned by one Payment Bank. A Payment Bank may retain its identity and enabled state without mappings; each Provider has at most one code for that bank, and each code identifies at most one bank within that Provider. _Avoid_: Global Bank Code, Channel Tag

**Transfer Attempt History**: The Admin view of the sequential Transfer Attempts belonging to one Withdrawal, including each attempt's Payment Channel Snapshot, transaction references, status, error, and completion audit. _Avoid_: Withdrawal History, Provider Log, Transfer Retry Log

**Payment Transaction Data**: The Admin diagnostic view of the latest Provider initiation request and synchronous response recorded for one Payment Transaction. It is distinct from asynchronous Callback Payload. _Avoid_: Command DTO, API Response

**Payment Transaction Diagnostics**: The role-protected Admin diagnostic view of safe Payment Transaction summaries across Collection and Transfer, with diagnostic data, Provider Callback Logs, and Callback Payload loaded only on demand. A Withdrawal's sequential Transfer Attempts remain separate Payment Transactions, while secrets, endpoints, and diagnostic bodies never enter the list response. _Avoid_: Payment Transaction Administration, Deposit List, Withdrawal List, Payment Transaction Export

### Customer Operations

**Customer Credential Administration**: The Admin capability to replace a selected Customer's login password without knowing the old password. It enforces the Customer Password Rule, never reveals credential data, and keeps that Customer's existing sessions after the change commits. _Avoid_: Customer Password Recovery

**Customer Payment Password Administration**: The Admin capability to reset a selected Customer's Customer Payment Password to the unset state. It never accepts or generates a replacement, clears the Customer's shared payment-password failure and lock state, and keeps existing Customer Sessions. _Avoid_: Payment Password Replacement, Payment Password Recovery

**Customer Access Administration**: The Admin capability to enable or disable a Customer without deleting the identity. Disablement revokes Customer Sessions and blocks active Customer operations while leaving existing financial records, Provider callbacks, Admin processing, and passive referral effects intact. _Avoid_: Customer Deletion, Financial Freeze

**Customer Administration**: Read-mostly management of existing Customers through a paginated list, detail view, and Customer Descendant Viewing, with dedicated operations for credentials, access status, Real Customer Classification, Customer Agent Classification, Referral Tier, enabling automatic Referral Tier Progression, Customer Daily Earning Rate Override, the saved Withdrawal Account, and Customer Balance Administration. It cannot create or delete Customers or generically edit identity, Customer Profile, referral, or financial data. _Avoid_: Customer CRUD

**Customer Descendant Viewing**: The read-only Admin capability to inspect all Customer Descendants of one selected Customer, with each member's Customer Descendant Depth. Its all-depth scope does not change Customer Team statistics or Referral Rewards.

**Operational Statistics**: The role-protected Admin read model for Customer acquisition, successful Deposit activity and amounts, paid Withdrawal amounts, Customer activity, and generated Work Earnings, presented by the Statistics Dashboard for a Statistics Viewer. Every metric excludes facts owned by currently non-real Customers; acquisition categories independently follow the direct Referrer's current Customer Agent Classification, without rewriting the underlying business records. _Avoid_: Financial Ledger, Customer Summary, Stored Dashboard Total

**Invited Registration Customer**: A current, non-deleted Real Customer whose current, non-deleted direct Referrer is classified as a non-agent, counted once by the referred Customer's registration time. The Referrer's Real Customer Classification and either Customer's Account Status do not filter this contribution. _Distinct from_: Direct Registration Customer. _Avoid_: Qualified Direct Referral, Team Customer, Referral Relationship Count

**Invited Ever-Deposited Customer**: An Invited Registration Customer who is also an Ever-Deposited Customer, counted once by their earliest paid Deposit. The referred Customer's current Real Customer Classification determines inclusion, while the Referrer's current Customer Agent Classification determines the acquisition category. _Distinct from_: Direct Ever-Deposited Customer. _Avoid_: Invited Registration Customer, Qualified Direct Referral, Deposit Record Count

**Direct Registration Customer**: A current, non-deleted Real Customer whose current, non-deleted direct Referrer is classified as an agent, counted once by the referred Customer's registration time. The Referrer's Real Customer Classification and either Customer's Account Status do not filter this contribution. _Distinct from_: Invited Registration Customer, Team Customer. _Avoid_: Qualified Direct Referral, Referral Relationship Count

**Direct Ever-Deposited Customer**: A Direct Registration Customer who is also an Ever-Deposited Customer, counted once by their earliest paid Deposit. The referred Customer's current Real Customer Classification determines inclusion, while the Referrer's current Customer Agent Classification determines the acquisition category. _Distinct from_: Invited Ever-Deposited Customer. _Avoid_: Qualified Direct Referral, Deposit Record Count

**First Deposit Customer**: A Customer whose earliest successful Collection Payment Sub-Transaction falls in the queried Operational Statistics interval. Provider success and Admin Deposit Completion participate equally. A Customer can be a First Deposit Customer only once. _Avoid_: First Deposit Record, INITIAL Payment Type, Qualified Direct Referral

**Customer Balance Administration**: The Admin capability to add a positive amount to a selected Customer as a Company Reward or deduct a positive amount as a Penalty. Each operation atomically changes Customer Balance and appends the matching immutable Customer Balance Ledger Entry without changing Deposit or Withdrawal totals. _Avoid_: Balance Edit, Manual Deposit, Manual Withdrawal

## Lottery Administration

**Lottery Administration**: The Admin capability to configure Lottery Rounds, their start and draw times in the selected Admin display time zone while `NOT_STARTED`, Lottery Prize Slot counts and reward amounts, Virtual Lottery Entry Counts, winner selections, and Lottery Activity Status. Slot counts, amounts, and selections can change until the round is `SETTLED`, published results are immutable, and Lottery Progress Status belongs to scheduled processing; canonical Lottery terms belong to the [Customer Platform](../mobile/CONTEXT.md#lottery).
