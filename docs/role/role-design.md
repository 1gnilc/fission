# Role Design

This document is the mandatory routing guide for every new or changed Admin-facing API, Permission, Menu, Button Menu access code, page, drawer, batch action, Setting group, or managed business workflow. It decides whether the change belongs to an existing Administration Module, requires a new module, or has evidence for a role split.

The repeatable current Role catalog is owned by the [final catalog initializer](../../apps/server/deploy/sql/21_admin_capability_roles.sql) and its [exact expected-catalog fixture](../../apps/server/fission-core/src/test/resources/sql/fixture/admin_capability_role_expected_catalog.txt). Domain terms come from the [Admin System glossary](../../apps/admin/CONTEXT.md), and the durable module-first decision is recorded by [ADR-0040](../adr/0040-prefer-module-level-admin-management-roles.md).

## Invariants

- An Admin User is an identity; a Role is a reusable access set. Admin Users and Roles remain many-to-many, and effective access is the Permission/Menu union.
- The mandatory `admin` Role supplies only Admin shell and self-service access. Business management belongs to independently assignable Management Roles.
- The final role-catalog initializer composes the Default Admin with every built-in Admin Management Role only on pristine empty-database provisioning. This is an initial assignment policy, not Baseline access; historical bindings prevent repeated initialization from restoring a Management Role that an operator later removes.
- A built-in Management Role starts at an Administration Module, not an endpoint, button, username, job, or historical assignment signature.
- Each built-in Role is independently usable with the mandatory `admin` Role and directly contains its required navigation, queries, buttons, and bounded cross-module read dependencies.
- A built-in Role is split only for an explicitly confirmed, recurring separation of duties that the current Permission and Menu targets can enforce.
- Environment-specific combinations such as read-only or no-delete access use Custom Roles instead of expanding the built-in catalog.
- Built-in Permission and Menu grants are versioned exact allowlists. A new target joins no Role automatically.
- Shared update operations remain one capability. If one update target also changes enabled, disabled, status, priority, or configuration fields, the Role that owns the update owns the whole operation.
- Role checks and Role composition stay outside business workflows. Authorization continues through the existing Permission/Menu and `gnilc-auth` boundaries; business code does not branch on Role codes.
- New built-in Role names describe abilities and contain no “员”. New Role codes use `view`, `manage`, `process`, `review`, or `execute`; retained `manager` and `viewer` codes are compatibility exceptions.

## Decision Tree

Complete every branch that applies before changing production assets. The branch is complete only when every new or changed Permission and Menu has an explicit destination or an explicit no-role-impact conclusion.

### 1. Does the change create or alter an Admin access surface?

- **No**: record that it has no Admin Role impact and stop this tree.
- **Yes**: inventory every affected API Permission, Page Menu, Button Menu access code, and required ancestor Menu, then continue.

Authentication, Customer-only APIs, public access, and internal tasks do not become Admin Role grants merely because their implementation lives in Server.

### 2. Is the access mandatory for every Admin User?

- **Yes**: changing the `admin` Baseline requires explicit confirmation that every Admin User needs the access for sign-in, route loading, current-user self-service, or another universal Admin shell function. Update the exact Baseline allowlist only after that confirmation.
- **No**: continue to an independently assignable Management Role.

Business pages, business data queries, administrative mutations, operational diagnostics, and configuration management are not Baseline access.

### 3. Does the change belong to an existing Administration Module?

- **Yes, and every holder of that Role needs it to perform the Role's named responsibility**: propose an explicit addition to that Role's Permission/Menu allowlist and continue to Branch 4.
- **Yes, but only an environment-specific subset needs it**: keep the built-in Role unchanged and use a Custom Role.
- **No**: continue to Branch 5.

Do not infer membership from a URL prefix, controller package, sidebar root, or adjacent page. Use the business resource or complete workflow named by the Role.

### 4. Is another module queried only to make the consuming module work?

- **Yes**: add only the exact read Permission to the consuming Role. Keep the provider module's Page Menu, Button Menus, and write Permissions out of the consuming Role.
- **No**: keep grants within the owning module.

Confirmed examples are the model:

- customer withdrawal-account management and withdrawal execution may read `POST:/payment-bank/list` without receiving Payment Bank management;
- customer deposit viewing and processing may read `POST:/payment-channel/list` without receiving Payment Channel management;
- Product management may read `POST:/market/category/list` without receiving Product Category management.

After resolving the dependency, continue to Branch 6.

### 5. Is this a new Administration Module or a justified split?

Use a new built-in Role only when one of these branches is proven:

- **New module**: the resource or workflow is independently assignable, has a stable business meaning, and does not fit an existing Role's named responsibility. Start with one self-contained `manage` Role, or `view` when the module is inherently read-only.
- **Recurring separation of duties**: current project evidence shows that the responsibility must be independently granted and revoked, and existing API Permission plus Menu targets enforce the boundary. Create the smallest number of self-contained roles using `view`, `process`, `review`, or `execute` as appropriate.
- **Neither**: keep the existing module boundary. Use a Custom Role for an environment-specific combination.

A theoretical future need is not evidence. A shared API target or shared Button Menu access code cannot support a genuine split; change the interface in a separately confirmed scope or keep the operation together.

### 6. Does the UI and API boundary remain usable and enforceable?

For every affected Role, verify all of the following:

- `admin + target Role` can enter the owning page and complete the named responsibility without a supporting Role;
- every visible action has its required backend Permission;
- every granted Page Menu has its full ancestor closure;
- cross-module dependencies expose neither the provider page nor provider writes;
- embedded diagnostics expose only the confirmed evidence actions, not a broader list page;
- removing one Role from an Admin User leaves the user's other Role capabilities unchanged;
- a future Target has not entered the Role merely because its URL or resource name is similar.

If any item fails, return to Branch 3 or Branch 5 instead of adding a compensating Role dependency.

### 7. Record and verify the decision

- Update the final catalog initializer and exact expected-catalog fixture together.
- Update this tree only when a module leaf, split rule, or routing branch changes.
- Update `apps/admin/CONTEXT.md` only when domain vocabulary changes; keep Permission/Menu implementation details out of the glossary.
- Record a new or superseding ADR only for a hard-to-reverse, surprising trade-off.
- Update initialization SQL, migrations, and tests only after the role decision is confirmed.
- Verify exact allowlists, Menu closure, self-contained use, adjacent-module denial, and existing Admin User Effective Access before completion.

## Current Built-in Leaves

The leaf list routes changes; the catalog initializer and expected-catalog fixture own the exact grants.

```text
Built-in Role Catalog (33)
├── Baseline (2)
│   ├── admin
│   └── customer
├── Compute Wallet (2)
│   ├── compute-wallet:record:view
│   └── compute-wallet:setting:manage
├── Customer (4)
│   ├── customer:account:manage
│   ├── customer:balance-and-earning:manage
│   ├── customer:referral:manage
│   └── customer:withdrawal-account:manage
├── Finance (9)
│   ├── finance:deposit:view
│   ├── finance:deposit:process
│   ├── finance:withdrawal:review
│   ├── finance:withdrawal:execute
│   ├── finance:payment-channel:manage
│   ├── finance:payment-bank:manage
│   ├── finance:deposit-amount:manage
│   ├── finance:withdrawal-amount:manage
│   └── finance:payment-transaction-diagnostics:view
├── Setting (4)
│   ├── setting:customer-operations:manage
│   ├── setting:payment-withdrawal:manage
│   ├── setting:referral-rules:manage
│   └── setting:log:view
├── Content (4)
│   ├── content:banner:manage
│   ├── content:news:manage
│   ├── content:announcement:manage
│   └── content:about-us:manage
├── Lottery (1)
│   └── lottery:manage
├── Market (2)
│   ├── market:category:manage
│   └── market:product:manage
└── Retained bounded Roles (5)
    ├── rbac:manager
    ├── i18n:manager
    ├── image:manager
    ├── statistics:viewer
    └── customer-ledger:viewer
```

The migration-only Custom Role `setting:referral-level:manage` is not a built-in leaf and must not enter repeatable initialization. After migration it is operator-owned Custom Role data.

## Frozen Decision

ADR-0040 records the module-first catalog policy. ADR-0050 records the independent Compute Wallet module and preserves its established record-viewing and rule-management separation. Reopening another leaf or split requires an explicit new decision; ordinary feature implementation follows the tree without silently changing the policy.
