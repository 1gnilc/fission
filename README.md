# Fission Monorepo

[中文文档](README.zh-CN.md)

This repository contains the Fission product as a pnpm and Turborepo monorepo based on [Vue Vben Admin](https://github.com/vbenjs/vue-vben-admin).

## Applications

- `apps/admin`: Vue 3 + Element Plus administration UI, derived from Vben's `web-ele` application.
- `apps/mobile`: independent Vue 3 + Vant Customer application.
- `apps/server`: Spring Boot 3 and Maven multi-module product backend, including reusable authentication and RBAC modules.

Reusable Vben-derived workspace packages and tooling remain under `packages/`, `internal/`, and `scripts/`.

## Requirements

- Node.js `^22.18.0 || ^24.0.0`
- pnpm `>=11.0.0`
- JDK 17+
- Maven 3.8+
- Docker for the server integration test suite

## Development

```bash
nvm use
pnpm install
pnpm dev
```

The unified launcher reads starting ports from [`apps/admin/.env.development`](apps/admin/.env.development), [`apps/mobile/.env.development`](apps/mobile/.env.development), and [`apps/server/fission-bootstrap/src/main/resources/application.yml`](apps/server/fission-bootstrap/src/main/resources/application.yml). It reserves the first available port at or above each configured value without terminating existing listeners, passes transient overrides to each service, points both frontend proxies at the selected Server port, and reports the actual URLs. The `pnpm dev:admin`, `pnpm dev:mobile`, and `pnpm dev:server` commands remain available for manually coordinated single-service work.

## Build and test

```bash
pnpm build
pnpm check
pnpm test
pnpm test:workspace
pnpm test:admin
pnpm test:mobile
pnpm test:server
pnpm verify
pnpm verify:server
```

`pnpm test` runs the workspace frontend suite, Mobile tests, and Docker-free Server tests. `pnpm verify` runs the complete verification stage: the Docker-backed Server integration suite followed by full-stack browser tests. Use the scoped commands for faster iteration.

See [apps/server/README.md](apps/server/README.md) for the server architecture and [Server test infrastructure](docs/test/test-strategy.md) for Maven lanes and disposable services.

## Repository guidance

[AGENTS.md](AGENTS.md) records collaboration and code-style preferences. The [context index](CONTEXT.md) introduces the business model, and the [ADR index](docs/adr/README.md) separates current decisions from superseded history. Consult these references as needed.
