# Admin System

## Identity and roles

- An **Admin User** is an operator with an administrative identity. The **Current Admin User** is the operator represented by the active **Admin Session**.
- **Current Admin Self-Service** concerns the operator's own account. **Admin User Administration** concerns an account selected for management.
- The **Default Admin Baseline** is the initial administrator identity and its essential access. The **Admin Access Baseline Role** provides the access common to every Admin User.
- An **Administration Module** is a resource or workflow that can be assigned as a unit of responsibility.
- A **Management Role** grants responsibility for a module or an independently assignable part of it.
- A **Built-in Role** belongs to the system-maintained catalog. A **Custom Role** is an operator-defined combination of access rights.
- A **Built-in RBAC Resource** is a system-maintained role, permission, or menu. Assigning a resource to a built-in role does not confer built-in status.

## Navigation

- The **Current Admin Navigation Route Tree** is the set of reachable menus available to the current operator.
- **Menu Authorization Closure** includes a role's menu grants and the ancestors that connect them to the root.
- **Menu Disablement** hides a branch while retaining its grants. **Menu Subtree Removal** deletes the branch and its grants.
- A **Button Menu** represents an action whose visibility depends on an access code. A backend permission governs access to the operation.

## Dynamic internationalization

- A **Message Key** identifies one dynamic message across locales and categories.
- An **I18n Message Category** groups messages for administration and delivery. A message keeps its identity when its category changes.
- The **I18n Fallback Locale** supplies text missing in the requested locale.

## Administration and diagnostics

- **Pending Work** is a count of records awaiting operator attention in a module. A **Pending Withdrawal** is a withdrawal included in that count, which can cover several processing stages.
- A **Setting Log** records an operator's change to a runtime Setting.
- A **Withdrawal Remark** is an internal note. A **Transfer Description** accompanies the payment sent to the provider.
- A **Provider Order Query** retrieves the provider's view of a transaction. **Transfer Reconciliation** records an operator's conclusion about a transfer attempt.
- A **Mch Balance Query** checks a merchant's balance with a payment provider. **Payment Channel Available Balance** is the last balance observed for that channel.
- **Admin Deposit Completion** records a deposit payment confirmed by an operator, independently of provider notifications.
- A **Provider Callback Log** records one notification delivery. Its **Provider Callback Log Result** describes how Fission handled the delivery, independently of the payment outcome.
- **Callback Payload** is the input from an asynchronous notification. **Payment Transaction Data** refers to the initiation request and synchronous response.
- A **Payment Bank Import** uses operator-supplied bank mappings. Bank List Synchronization uses the provider's list.

## Operational statistics

- **Operational Statistics** are measures of customer acquisition, activity, and financial operations for reporting.
- An **Invited Registration Customer** has a non-agent referrer. A **Direct Registration Customer** has an agent referrer. Both categories describe customers with a referrer.
- **Invited Ever-Deposited Customer** and **Direct Ever-Deposited Customer** refer to customers in those acquisition categories who have made a successful deposit.
- A **First Deposit Customer** made their first successful deposit during the reporting period. An Ever-Deposited Customer may have first deposited before that period.
