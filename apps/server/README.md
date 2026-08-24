# Fission

[中文文档](README.zh-CN.md)

Fission Server is the Spring Boot product backend for the Admin System and Customer Platform. Its Maven reactor combines reusable authentication, authorization, RBAC, configuration, and test-support modules with the Fission application workflows for content, Customers, finance, market, payments, referrals, Settings, and Withdrawals.

Packages remain purpose-specific: `com.gnilc.auth.authn.*` is reusable authentication, `com.gnilc.auth.authz.*` is reusable authorization, and `com.gnilc.fission.*` contains product-specific adapters and business workflows.

## Modules

- `gnilc-common`: parent/aggregator for common modules.
- `gnilc-common/gnilc-common-core` (`gnilc-common-core`): shared response, paging, bean-copy, validation, and exception utilities.
- `gnilc-common/gnilc-common-config` (`gnilc-common-config`): inert shared Spring infrastructure imported explicitly by runtime modules.
- `gnilc-common/gnilc-test-support` (`gnilc-test-support`): behavior-neutral shared test containers, cleanup, and test utilities.
- `gnilc-auth`: parent/aggregator for authentication and authorization modules.
- `gnilc-auth/gnilc-auth-core` (`gnilc-auth-core`): core access decisions, permission providers, and optional Servlet authentication/authorization adapters.
- `gnilc-auth/gnilc-auth-rbac` (`gnilc-auth-rbac`): RBAC entities, mappers, services, controllers, permission providers, and cache behavior.
- `fission-core`: product-specific Admin, Customer, content, finance, image, market, payment, referral, Setting, session, and Withdrawal workflows.
- `fission-bootstrap`: executable application and whole-application integration boundary.

## Authorization core

Authentication establishes a principal but grants no access. Authorization is the separate process that determines whether an Access Identity may access an Access Target; it comprises Access Context Adaptation, Permission Resolution, and Permission Checking, while denied-outcome handling occurs afterward.

The authorization core defines `AccessContext` (`AccessEnvironment`, `AccessIdentity`, and `AccessTarget`), `Permission`, the granted- and required-permission provider contracts, and `AccessDecision`. These types contain authorization facts and contracts rather than Servlet, database, cache, or response objects.

`AccessContextAdapter` owns Access Context Adaptation from an execution environment. `AccessEnvironmentResolver`, `AccessIdentityResolver`, and `AccessTargetResolver` are optional helper seams that an adapter may compose.

Concrete `GrantedPermissionsProvider` and `RequiredPermissionsProvider` implementations own Permission Resolution for the Access Environments they support. `AccessDecision` orchestrates those providers and applies the Permission Checking strategy to produce an allow or deny result.

`AccessDenied` runs only after `AccessDecision` returns false. `AccessDeniedContext` carries execution-environment denial data separately from authorization facts, while ordered `AccessDeniedHandler` strategies own the environment-specific response; none participates in Authentication, Permission Resolution, or Permission Checking.

## Optional Servlet authentication

Applications can opt in to the authentication filter by defining one or more `ServletAuthenticationHandler` beans. If no handler bean exists, the authentication filter is not registered.

Multiple handlers are ordered by Spring order. A handler that does not support the current request is skipped; if no handler supports the request, the filter chain continues and authorization decides whether anonymous access is allowed. A failed authentication stops the chain and returns 401 by default. Authorization failures remain separate and are handled by the existing access-denied path.

## Response body codes

`R.code` is independent from the HTTP status code and does not enforce a value range. Read HTTP status from the transport response and the application result from the JSON body. The built-in `ResponseCode` convention currently uses `0` for success, `10000-19999` for common business/request failures, and `20000-29999` for authentication, session, and authorization failures.

## Requirements

- JDK 17+
- Maven 3.8+

## Build and test

From the repository root, use the cross-platform pnpm scripts:

```bash
pnpm dev:server
pnpm build:server
pnpm test:server
pnpm verify:server
```

The Node runner in `scripts/maven.mjs` selects `mvnw` on macOS/Linux or `mvnw.cmd` on Windows when wrapper files are present. Otherwise, it falls back to `mvn`/`mvn.cmd` from `PATH`.

Maven can also be invoked directly from this directory:

```bash
# Fast Surefire tests: *Test and *ControllerTest
mvn test

# Full verification: Surefire plus Failsafe *IT/*MapperIT/*CacheIT/*ApiIT
# Docker is required for Testcontainers MySQL 8 and Redis 8.
mvn verify

# Build the reactor after verification
mvn clean package
```

## Profile-specific S3 configuration

S3 values are configured under `app.s3` in `application-dev.yml` and `application-prod.yml`; the base `application.yml` does not contain S3 settings. Start the backend normally with `pnpm dev:server`, or run/debug `FissionBootApplication` directly in IntelliJ IDEA.

The tracked `application-dev.yml` uses environment-backed, non-sensitive development placeholders. Override the database through `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`; override S3 through the corresponding `APP_S3_*` variables and the callback origin through `APP_PAYMENT_CALLBACK_BASE_URL`. Never place live credentials in the tracked file or rely on `skip-worktree` as a delivery or security boundary. Production startup requires its own complete endpoint, bucket, credentials, and public base URL; never copy development values into the production profile.

Production Customer location lookup requires `IP2LOCATION_DB_PATH` to reference a readable IP2Location LITE DB3 IPv6 BIN. The BIN is deployment data and must not be committed; development and tests may omit it and will still record Client IP without location fields.

All tests live under the owning module's `src/test`; there is no `src/intg-test` source set. Integration tests use disposable Testcontainers services, never H2, local services, or shared services. See the mandatory [testing guide](../../docs/test/testing-guide.md) for naming, module selection, cleanup, and HTTP assertion policy.

## Commit convention

Commit messages should follow the project convention in [.github/commit-convention.md](../../.github/commit-convention.md).
