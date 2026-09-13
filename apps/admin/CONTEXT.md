# Admin System

Admin is the operator-facing application for identity, access, content, Customers, finance, market resources, and Settings. The [Customer Platform](../mobile/CONTEXT.md) owns the underlying Customer business concepts.

## Identity And Access

**Admin User**: An administrator identity, distinct from a Customer, with its own session and RBAC subject.

**Current Admin User**: The administrator represented by the active session; self-service targets this identity rather than a selected account.

**Admin User Administration**: Management of another administrator's profile and role assignments, distinct from self-service; the current operator cannot disable or delete their own account.

**Default Admin Baseline**: The recoverable bootstrap administrator and mandatory access bindings. Reinitialization preserves existing credentials and profile data.

**Admin Access Baseline Role**: The mandatory `admin` role for shell and self-service access, without ordinary business management.

**Administration Module**: A complete resource or workflow that forms a useful unit of operator responsibility.

**Management Role**: An independently assignable set of access for a module or an established separation of duties; it describes a capability rather than a job or person.

**Custom Role**: An operator-owned access combination for an environment-specific need.

**Built-in RBAC Resource**: A system-maintained Role, Permission, or Menu whose protected identity is independent of its assignments. The [role catalog](../../docs/role/role-design.md) explains the current access model.

## Navigation And Messages

**Current Admin Navigation Route Tree**: The enabled, reachable menus available to the current administrator, including ancestors needed to reach usable pages.

**Menu Authorization Closure**: Granted menus plus their required ancestors; disabled menus can remain granted while absent from navigation.

**Button Menu**: A frontend action whose access code controls visibility independently of backend API enforcement.

**Message Key**: The globally unique identity of a dynamic message across locales and categories.

**I18n Message Category**: The mutable grouping used for message administration and runtime bundles, independent of message identity. Dynamic messages provide optional display text to business resources; [ADR-0010](../../docs/adr/0010-keep-dynamic-i18n-auxiliary-to-business-resources.md) explains their separate lifecycle.

## Operator Capabilities

**Customer Administration**: Management of existing Customers through dedicated account, access, referral, earning-rate, withdrawal-account, and balance operations; it has no generic Customer create, delete, or profile-edit operation.

**Customer Credential Administration**: Replacement of a selected Customer's login password without the old password, preserving existing sessions.

**Customer Payment Password Administration**: Reset of the Customer's shared payment password to unset, clearing its failure/lock state without assigning a replacement or ending sessions.

**Customer Balance Administration**: A Company Reward or Penalty that changes balance with matching Ledger evidence, without changing Deposit or Withdrawal totals.

**Pending Work**: The count of actionable records displayed by an accessible menu's badge, without claiming or transitioning those records.

**Pending Withdrawal**: A non-final Withdrawal counted as Pending Work, covering review, initiation, active Transfer, and retry-pending states.

**Announcement Recipient Search**: A bounded phone-prefix lookup exposing Customer identity and qualified phone details for recipient selection, independently of Customer management access.

**Setting Administration**: Grouped editing of fixed runtime business rules rather than arbitrary key/value creation.

## Payment Operations

**Withdrawal Remark**: An internal operator note, separate from the Provider-facing Transfer Description and immutable completion reasons.

**Transfer Reconciliation**: An audited operator resolution of a specified Transfer Attempt after external verification; it can confirm acknowledgement, success, or failure, with optional explanatory evidence.

**Withdrawal Rejection Reason**: The required explanation for declining a Withdrawal during review, distinct from stopping further payment attempts.

**Withdrawal Termination Reason**: The required, immutable explanation for ending a Withdrawal after a failed Transfer Attempt and releasing its hold.

**Manual Transfer Acknowledgement**: The first administrator confirmation that a specified Transfer Attempt was accepted, with its operator, time, and optional evidence; it is separate from final payment completion.

**Withdrawal Recipient Change Reason**: Optional context accompanying an audited replacement of one Withdrawal's recipient snapshot.

**Provider Order Query**: A read-only Provider check supplying optional evidence for reconciliation, without applying a business status change.

**Mch Balance Query**: An explicitly requested Provider merchant-balance query, distinct from Customer Balance.

**Payment Channel Available Balance**: The potentially stale snapshot from the latest successful Mch Balance Query, used for operator information rather than Transfer eligibility.

**Admin Deposit Completion**: An audited INITIAL payment recorded through the same payment application as a verified callback, using an explicit original Provider Amount; it creates no Provider Callback Log.

**Provider Callback Log**: Diagnostic evidence of one Provider HTTP delivery, independent of whether it applies, duplicates, conflicts with, or fails to establish a payment fact.

**Payment Transaction Diagnostics**: The permission-controlled view of transaction summaries and on-demand initiation data and callback evidence.

## Statistics

**Operational Statistics**: Read models derived from business facts using the current Real Customer Classification; [ADR-0038](../../docs/adr/0038-derive-operational-statistics-from-current-real-customer-classification.md) owns the metric definitions.

**Invited Registration Customer**: A referred Customer counted against a currently real Referrer, independently of the referred Customer's own real classification.

**Invited Ever-Deposited Customer**: A referred Customer with a paid Deposit, counted only when both that Customer and the direct Referrer are currently real.

**First Deposit Customer**: A Customer counted once by the earliest successful Collection payment, including Admin Deposit Completion.
