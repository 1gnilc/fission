# Admin System

The Admin System provides authenticated administration of administrator accounts, RBAC resources, navigation, and dynamic internationalization messages.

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

**About Us Content Administration**: The Content Manager capability to read and update the singleton About Us Content body. It provides no create, delete, enable, disable, or version operation.

**Announcement Recipient Search**: The bounded national-phone-prefix lookup used to add Customers to a Targeted Announcement without enumerating the Customer population; each result is qualified by Country Calling Code. It is authorized independently from Customer Administration, retains Customer ID only as the recipient identity, exposes Country Calling Code and phone only, and does not use Customer Account Status. _Avoid_: Customer List, User Picker

## Customer Finance

**Setting Administration**: Admin management of the fixed runtime business rules through Registration, Withdrawal, Payment, Referral Level Reward, Work Schedule, and Customer Support groups. It does not expose arbitrary key/value creation or deletion. _Avoid_: Generic Setting CRUD

**Withdrawal Export**: An `.xlsx` representation of all Customer Withdrawals matching the active Admin filters, generated by the backend and returned directly as the export response. An empty result is a business error and does not create a file.

**Withdrawal Remark**: An internal Admin note attached to a Withdrawal. It is never sent to the Payment Provider as a Transfer Description. _Avoid_: Admin Remark, Transfer Remark

**Transfer Reconciliation**: A single-Withdrawal Admin operation used when an active Transfer Attempt lacks a conclusive callback. After external verification, Admin may confirm acknowledgement, success, or failure with a required reason; final success and failure record the Admin identity, reason, and completion time on the Payment Transaction. Provider Order Query may supply optional evidence but is never a prerequisite for reconciliation or retry. _Avoid_: Mark Paid, Batch Paid, Manual Callback

**Provider Order Query**: An Admin-triggered, read-only query of one Collection or Transfer Payment Transaction against its snapshotted Payment Provider. Its verified result is displayed only in the active dialog, is not persisted, does not change financial state, and is not a prerequisite for Admin Deposit Completion, Transfer Reconciliation, or retry. _Avoid_: Reconciliation, Manual Callback, Automatic Status Sync

**Mch Balance Query**: An Admin-triggered query of one Payment Channel's Provider merchant balance. It is never executed automatically while loading a list and does not inspect a Customer Balance. _Avoid_: Merchant Balance Query, Customer Balance Query, Automatic Channel Health Check

**Payment Channel Available Balance**: The nullable, potentially stale operational snapshot saved from the latest successful Mch Balance Query. It assists Admin channel selection but does not filter channels, reject Transfers, or establish Provider availability. _Avoid_: Customer Available Balance, Transfer Limit, Channel Health

**Deposit Export**: An `.xlsx` representation of all Deposits matching the active Admin filters, generated by the backend and returned directly as the export response. An empty result is a business error and does not create a file.

**Ledger Export**: An `.xlsx` representation of all Customer Ledger entries matching the active Admin filters, generated by the backend and returned directly as the export response. An empty result is a business error and does not create a file.

**Admin Deposit Completion**: An Admin financial operation that manually confirms an eligible Deposit as paid through the same Deposit Completion workflow used after a validated provider callback. It is not a provider callback. _Avoid_: Manual Callback, Callback Repair

**Provider Callback Log**: The append-only diagnostic record of one Provider HTTP callback delivery for a Payment Transaction. Its Payment Operation distinguishes a Collection Callback from a Transfer Callback; each delivery is independent, while Admin Deposit Completion never creates one. _Avoid_: Payment Callback Log

**Provider Callback Log Result**: The stable diagnostic classification of one logged delivery: `APPLIED`, `DUPLICATE`, `INVALID`, `OUTCOME_CONFLICT`, or `PROCESSING_FAILED`. A bounded, sanitized message carries the specific reason without expanding the enum. _Avoid_: Callback Processing Result, Provider Outcome

**Callback Payload**: The Query, Form, JSON, or text Provider input that a Payment Channel Strategy actually reads to parse and verify one callback delivery. A Provider Callback Log records its bounded text representation rather than assuming it is an HTTP body; binary and file-stream callbacks are outside the current scope. _Avoid_: Raw Body, Binary Payload, File Payload

**Customer Credential Administration**: The Admin capability to replace a selected Customer's login password without knowing the old password. It enforces the Customer Password Rule, never reveals credential data, and keeps that Customer's existing sessions after the change commits. _Avoid_: Customer Password Recovery

**Customer Payment Password Administration**: The Admin capability to reset a selected Customer's Customer Payment Password to the unset state. It never accepts or generates a replacement, clears the Customer's shared payment-password failure and lock state, and keeps existing Customer Sessions. _Avoid_: Payment Password Replacement, Payment Password Recovery

**Customer Access Administration**: The Admin capability to enable or disable a Customer without deleting the identity. Disablement revokes Customer Sessions and blocks active Customer operations while leaving existing financial records, Provider callbacks, Admin processing, and passive referral effects intact. _Avoid_: Customer Deletion, Financial Freeze

**Customer Administration**: Read-mostly management of existing Customers through a paginated list and detail view, with dedicated operations for credentials, access status, Referral Tier, automatic Referral Tier state, Customer Daily Earning Rate Override, and the saved Withdrawal Account. It cannot create or delete Customers or generically edit identity, Profile, referral, or financial data. _Avoid_: Customer CRUD

**Customer Balance Administration**: The Admin capability to add a positive amount to a selected Customer as a Company Reward or deduct a positive amount as a Penalty. Each operation atomically changes available balance and appends the matching immutable Customer Ledger entry without changing Deposit or Withdrawal totals. _Avoid_: Balance Edit, Manual Deposit, Manual Withdrawal
