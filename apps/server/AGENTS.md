# Server Instructions

## Shared Backend Standard

- Before writing, changing, or reviewing backend code, read and follow the portable [`Backend Coding Standard`](../../.coding/backend/README.md). All rules under its `standard/` directory apply to Server code.
- This file contains only Server-specific additions and overrides. When a Server-specific rule or an accepted ADR conflicts with the portable standard, the Server-specific rule or ADR takes precedence.

## Domain

- Read [`CONTEXT.md`](CONTEXT.md) before changing authentication or authorization concepts.
- For administrator, RBAC-management, menu, or dynamic-internationalization behavior, also read [`../admin/CONTEXT.md`](../admin/CONTEXT.md) and the relevant ADRs in the root [`docs/adr/`](../../docs/adr/).
- Authentication establishes identity; authorization decides whether that identity may access a target. Do not merge those responsibilities.

## Authorization Boundaries

- Keep permission checking limited to allow/deny evaluation. Permission-source resolution and denied-response handling belong outside the decision component.
- Keep `AccessContext` limited to authorization facts. Servlet requests, responses, database connections, caches, and other execution objects belong in adapters or denied contexts.
- Treat `AccessContextAdapter` as the execution-environment boundary. Environment, identity, and target resolvers are optional helpers used to construct the context.
- Granted- and required-permission providers must opt into the current access environment so unrelated environments do not contribute permissions to one decision.
- Keep system-specific authentication, authorization, RBAC, and administration adapters under `com.gnilc.novum.*`; do not move them into the framework-neutral auth core.

## Session Boundaries

- Keep access-token, refresh-token, pairing, revocation, cache-key, and TTL details inside the shared session engine and its domain-specific session managers.
- Admin and Customer controllers consume their own session managers; they must not reconstruct token or Redis behavior or accept the other identity domain's tokens.

## API Contracts

- `R.code` is a JSON business code, not an HTTP status. Express HTTP status only through the transport layer, such as `ResponseEntity` or `HttpServletResponse`.

## Java Data Types

- Do not declare POJOs or transport data carriers as Java `record` types. Use ordinary classes with Lombok; prefer `@Value` for immutable data carriers and `@Data` where framework-managed mutation is required.

## Dependency Naming

- In Spring beans, constructor-injected fields and parameters whose type is `XxxService` or `XxxDao` must use a singular responsibility name ending in `Service` or `Dao`: for example, `PaymentBankService paymentBankService`, `CustomerPaymentPasswordService paymentPasswordService`, and `PaymentBankDao paymentBankDao`.
- Do not pluralize these dependency names or replace the `Service`/`Dao` suffix with role aliases such as `banks`, `messages`, or `repository`.
