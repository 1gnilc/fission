# Server Instructions

## Shared Backend Standard

- Before writing, changing, or reviewing backend code, read and follow the portable [`Backend Coding Standard`](../../.coding/backend/README.md). All rules under its `standard/` directory apply to Server code.
- This file contains only Server-specific additions and overrides. When a Server-specific rule or an accepted ADR conflicts with the portable standard, the Server-specific rule or ADR takes precedence.

## Domain

- Read the root [`CONTEXT.md`](../../CONTEXT.md), this module's [`Shared Server Vocabulary`](CONTEXT.md), and the relevant ADRs before changing Server behavior.
- Read [`../admin/CONTEXT.md`](../admin/CONTEXT.md) for administrator, RBAC management, navigation, dynamic internationalization, and operator-facing workflows.
- Read the Customer Platform [`../mobile/CONTEXT.md`](../mobile/CONTEXT.md) for Customer identity, editorial content, finance, market, referral, and customer-facing Setting workflows implemented in `fission-core`; read both application contexts when a workflow crosses them.
- Authentication establishes identity; authorization decides whether that identity may access a target. Do not merge those responsibilities.

## Authorization Boundaries

- Follow [ADR-0033](../../docs/adr/0033-separate-authentication-authorization-and-denied-handling.md) for the Authentication, Authorization, and Access Denied Handling pipeline.
- Keep `AccessContext` limited to authorization facts. Servlet requests, responses, database connections, caches, and other execution objects belong in adapters or denied contexts.
- Treat `AccessContextAdapter` as the Access Context Adaptation boundary. Environment, identity, and target resolvers are optional helpers used to construct the context.
- Granted- and required-permission providers own Permission Resolution and must opt into the current Access Environment so unrelated environments do not contribute permissions to one decision.
- `AccessDecision` orchestrates permission providers and applies the Permission Checking strategy. Access Denied Handling remains outside the decision and runs only after a denied result.
- Keep Fission-specific authentication, authorization, RBAC, and administration adapters under `com.gnilc.fission.*`; do not move them into the reusable, application-neutral `gnilc-auth` modules.

## Session Boundaries

- Follow [ADR-0014](../../docs/adr/0014-separate-customer-and-admin-identities.md) and [ADR-0017](../../docs/adr/0017-share-session-mechanics-without-sharing-identity.md). Controllers consume their identity domain's concrete session manager and must not reconstruct token behavior or accept the other domain's tokens.

## API Contracts

- Preserve an existing handler's HTTP method unless the task explicitly changes that published contract. New handlers default to the backend standard's POST shape; Provider callbacks retain the GET-and-POST exception in [ADR-0024](../../docs/adr/0024-route-provider-callbacks-through-payment-transaction-snapshots.md).
- `R.code` is a JSON business code, not an HTTP status. Express HTTP status only through the transport layer, such as `ResponseEntity` or `HttpServletResponse`.

## Java Data Types

- Do not declare POJOs or transport data carriers as Java `record` types. HTTP DTOs and VOs follow the backend standard's Lombok `@Data` shape; reserve `@Value` for internal immutable carriers that do not require framework-managed mutation.

## Verification

- Before writing, changing, reviewing, or running Server tests, read [`docs/test/testing-guide.md`](../../docs/test/testing-guide.md).
- Keep Java tests under the owning Maven module's `src/test`; do not use `src/intg-test`.
- Run fast Server tests with `mvn -f apps/server/pom.xml test`.
- Run the complete Server suite with `mvn -f apps/server/pom.xml verify`. It requires Docker for Testcontainers MySQL 8 and Redis 8; do not substitute H2, local services, or shared services.
