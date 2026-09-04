# Server Instructions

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

- Keep Controllers at the transport boundary: they parse request data, delegate workflows, and shape responses. Do not import DAOs, accept BOs as request bodies, or return BOs from HTTP handlers.
- Preserve an existing handler's HTTP method unless the task explicitly changes that published contract. New handlers default to POST with a JSON request DTO; Provider callbacks retain the GET-and-POST exception in [ADR-0024](../../docs/adr/0024-route-provider-callbacks-through-payment-transaction-snapshots.md).
- `R.code` is a JSON business code, not an HTTP status. Express HTTP status only through the transport layer, such as `ResponseEntity` or `HttpServletResponse`.

## Java Data Types

- Do not declare POJOs or transport data carriers as Java `record` types. Use Lombok `@Data` for HTTP DTOs and VOs; reserve `@Value` for internal immutable carriers that do not require framework-managed mutation.
- Give enums stored in the database and exposed through JSON one explicit stable protocol value and explicit parsing. Do not derive either contract from the Java enum constant name.

## Persistence Contracts

- When a full update must clear a nullable BO field to `null`, configure that field with MyBatis-Plus `FieldStrategy.ALWAYS`; do not rely on the default non-null update strategy.

## Verification

- Before writing, changing, reviewing, or running Server tests, read the evidence guidance in [`docs/test/testing-guide.md`](../../docs/test/testing-guide.md) and the technical lanes and isolation rules in [`docs/test/test-strategy.md`](../../docs/test/test-strategy.md).
