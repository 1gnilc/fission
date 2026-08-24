# Shared Server Vocabulary

This glossary owns backend concepts shared across the Admin System and Customer Platform; it is not a separate business context. Admin operation vocabulary remains canonical in [`apps/admin/CONTEXT.md`](../admin/CONTEXT.md), while Customer business vocabulary remains canonical in [`apps/mobile/CONTEXT.md`](../mobile/CONTEXT.md); neither is duplicated here.

## Authentication And Authorization

**Authentication**: Confirmation of which principal initiated an access. Successful authentication establishes identity but does not grant access by itself.

**Authorization**: Determination of whether an Access Identity may access an Access Target within an Access Context. It includes Access Context Adaptation, Permission Resolution, and Permission Checking, but not Authentication or Access Denied Handling.

**Access Context**: The authorization facts for one access: its environment, identity, target, and optional attributes. Runtime objects such as requests, connections, and caches are not access facts.

**Access Context Adaptation**: Translation of an execution-environment interaction into an Access Context before Authorization. It isolates runtime objects from authorization facts.

**Access Environment**: The execution environment in which an authorization decision occurs, such as Servlet, messaging, or a scheduled task. It prevents unrelated environments from contributing facts to one decision.

**Access Identity**: The identity fact participating in authorization, such as a user, anonymous visitor, system identity, service account, or task identity. _Avoid_: User, account

**Access Target**: The protected destination of an access, optionally qualified to distinguish variants such as an HTTP method or operation.

**Granted Permission**: A permission available to an Access Identity for one Access Decision. It may come from roles, groups, system identities, temporary grants, or anonymous defaults.

**Required Permission**: A permission demanded by an Access Target for one Access Decision.

**Public Access Permission**: A permission granted to every access without a role binding, including anonymous access. It does not imply that a corresponding navigation item is visible.

**Permission Resolution**: Derivation of Granted Permissions and Required Permissions for one Access Context. It does not compare those permission sets.

**Permission Checking**: Comparison of whether Granted Permissions satisfy Required Permissions within Authorization. It does not establish identity, resolve permission sources, or handle a denied outcome. _Avoid_: Authorization check

**Access Decision**: The allow or deny determination produced by Authorization for one Access Context.

**Access Denied Handling**: The environment-specific action taken after a denied access decision, such as returning an HTTP response, rejecting a message, or stopping a task.

## Image Storage

**Managed Image**: An image uploaded through Fission and confirmed as available for application use. Business resources reference it by its Image Object Key rather than by a public URL.

**Image Object Key**: The stable storage identity of a Managed Image. A public presentation URL may change without changing this identity. _Avoid_: Image URL, Image ID

**Image Upload**: The lifecycle that reserves storage for an image and ends when the stored object is confirmed as a Managed Image or the reservation expires.

## Settings

**Setting**: A backend-owned runtime business rule with one canonical name and value. It is distinct from deployment configuration and a temporary feature flag. _Avoid_: Business Setting, Application Property, Feature Flag

## Input Values

**Client Business String**: A Customer- or Admin-supplied business string whose exact submitted representation is part of its input contract. It preserves the distinction among `null`, empty, and whitespace-only input and follows [ADR-0022](../../docs/adr/0022-validate-client-business-strings-without-normalization.md) for validation and explicit numeric exceptions. _Avoid_: Normalized Input
