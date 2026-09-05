# Fission Monorepo

[English](README.md)

本仓库以 [Vue Vben Admin](https://github.com/vbenjs/vue-vben-admin) 的 pnpm + Turborepo 工具链为基础，包含三个核心应用：

- `apps/admin`：基于 Vben `web-ele` 的 Vue 3 + Element Plus 管理后台。
- `apps/mobile`：独立的 Vue 3 + Vant Customer 应用。
- `apps/server`：Spring Boot 3 + Maven 多模块产品后端，同时包含可复用的认证和 RBAC 模块。

可复用的 Vben 派生工作区包与工具保留在 `packages/`、`internal/` 和 `scripts/`。

## 环境要求

- Node.js `^22.18.0 || ^24.0.0`
- pnpm `>=11.0.0`
- JDK 17+
- Maven 3.8+
- 运行服务端集成测试时需要 Docker

## 开发

```bash
nvm use
pnpm install
pnpm dev
```

统一启动器从 [`apps/admin/.env.development`](apps/admin/.env.development)、[`apps/mobile/.env.development`](apps/mobile/.env.development) 和 [`apps/server/fission-bootstrap/src/main/resources/application.yml`](apps/server/fission-bootstrap/src/main/resources/application.yml) 读取起始端口。它不会终止现有监听器，而是为每个服务预留从配置值开始向上的首个可用端口，通过临时进程覆盖启动各服务，将两个前端代理都指向实际 Server 端口，并报告实际 URL。`pnpm dev:admin`、`pnpm dev:mobile` 和 `pnpm dev:server` 仍可用于需要人工协调的单服务开发。

## 构建和测试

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

`pnpm test` 会运行工作区前端测试、Mobile 测试和无需 Docker 的 Server 测试。`pnpm verify` 会运行完整验证阶段，包括依赖 Docker 的 Server 集成测试和全栈浏览器测试。可使用各 scoped 命令加快迭代。

服务端说明见 [apps/server/README.zh-CN.md](apps/server/README.zh-CN.md)，强制测试规范见 [docs/test/testing-guide.md](docs/test/testing-guide.md)。

共享 Agent 指令位于根目录 `AGENTS.md`。领域发现从根目录的[上下文索引](CONTEXT.md)开始，持久决策则查阅集中的 [ADR 索引](docs/adr/README.md)；加载规则见 [docs/agents/instruction-files.md](docs/agents/instruction-files.md)。
