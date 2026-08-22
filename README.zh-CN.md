# Novum Monorepo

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
pnpm dev:admin
pnpm dev:mobile
pnpm dev:server
```

开发端口从 [`apps/admin/.env.development`](apps/admin/.env.development)、[`apps/mobile/.env.development`](apps/mobile/.env.development) 和 [`apps/server/novum-bootstrap/src/main/resources/application.yml`](apps/server/novum-bootstrap/src/main/resources/application.yml) 中的配置值开始选择。起始端口被占用时，使用第一个未占用的更高端口，不修改这些文件也不终止已有进程；文档不重复当前端口值。Mobile 通过 `VITE_APP_PROXY_TARGET_PORT` 读取开发 API 代理端口；Server 选择更高的运行时端口时，可为当前 Mobile 进程临时覆盖该变量。

## 构建和测试

```bash
pnpm build
pnpm check
pnpm test:admin
pnpm test:mobile
pnpm test:server
pnpm verify:server
```

服务端说明见 [apps/server/README.zh-CN.md](apps/server/README.zh-CN.md)，强制测试规范见 [docs/test/testing-guide.md](docs/test/testing-guide.md)。

共享 Agent 指令位于根目录 `AGENTS.md`。领域发现从根目录的[上下文索引](CONTEXT.md)开始，持久决策则查阅集中的 [ADR 索引](docs/adr/README.md)；加载规则见 [docs/agents/instruction-files.md](docs/agents/instruction-files.md)。
