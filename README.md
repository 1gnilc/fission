# Novum Monorepo

[中文文档](README.zh-CN.md)

This repository contains the Novum product as a pnpm and Turborepo monorepo based on [Vue Vben Admin](https://github.com/vbenjs/vue-vben-admin).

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
pnpm dev:admin
pnpm dev:mobile
pnpm dev:server
```

Development port selection starts from [`apps/admin/.env.development`](apps/admin/.env.development), [`apps/mobile/.env.development`](apps/mobile/.env.development), and [`apps/server/novum-bootstrap/src/main/resources/application.yml`](apps/server/novum-bootstrap/src/main/resources/application.yml). If a starting port is occupied, use the first available higher port without editing these files or terminating the listener; do not duplicate current values in documentation. Mobile reads its development API proxy port from `VITE_APP_PROXY_TARGET_PORT`, which may be overridden for one process when Server selects a higher runtime port.

## Build and test

```bash
pnpm build
pnpm check
pnpm test:admin
pnpm test:mobile
pnpm test:server
pnpm verify:server
```

See [apps/server/README.md](apps/server/README.md) for the server architecture and [docs/test/testing-guide.md](docs/test/testing-guide.md) for mandatory server test conventions.

## Repository guidance

Shared agent instructions live in `AGENTS.md`. Start domain discovery from the root [context index](CONTEXT.md), then use the centralized [ADR index](docs/adr/README.md) for durable decisions. See [docs/agents/instruction-files.md](docs/agents/instruction-files.md).
