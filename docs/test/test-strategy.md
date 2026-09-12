# Server Test Infrastructure

This is a reference for the repository's test setup; test design and verification scope depend on the change.

| Test suffix | Execution |
| --- | --- |
| `*Test`, `*ControllerTest` | Surefire; fast tests without Docker |
| `*IT`, including `*MapperIT`, `*CacheIT`, and `*ApiIT` | Failsafe; integration tests with Docker |

Tests live in the owning Maven module's `src/test`. `pnpm test:server` runs the fast lane; `pnpm verify:server` runs Server verification. Root `pnpm verify` also runs browser tests.

## Infrastructure And Isolation

[gnilc-test-support](../../apps/server/gnilc-common/gnilc-test-support/README.md) supplies disposable MySQL and Redis containers, context initialization, guarded cleanup, and random-port HTTP support. Integration tests exercise those services rather than H2 or a developer's local services.

The deployment scripts in [deploy/sql](../../apps/server/deploy/sql/README.md) supply the test schema. Each module selects its scripts and owns its business fixtures.

Mapper/service tests can roll back their test transactions. HTTP tests run across a thread boundary, so `@ApiTest` resets the database and Redis and runs application-owned baseline seeders. Cleanup verifies that the endpoints belong to the disposable test containers before deleting data.
