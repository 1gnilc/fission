# Fission

[English](README.md)

Fission Server 是 Admin System 和 Customer Platform 的 Spring Boot 产品后端。Maven reactor 将可复用的认证、授权、RBAC、配置和测试支持模块，与内容、Customer、财务、市场、支付、推荐、Setting 和提现等产品流程组合在一起。

Java 包按职责区分：`com.gnilc.auth.authn.*` 是可复用认证，`com.gnilc.auth.authz.*` 是可复用授权，`com.gnilc.fission.*` 放置 Fission 产品特定的 adapter 和业务流程。

## 模块

- `gnilc-common`：common 模块的 parent/aggregator。
- `gnilc-common/gnilc-common-core`（`gnilc-common-core`）：共享响应、分页、Bean 拷贝、前置条件和异常工具。
- `gnilc-common/gnilc-common-config`（`gnilc-common-config`）：由运行时模块显式导入的惰性 Spring 共享基础设施。
- `gnilc-common/gnilc-test-support`（`gnilc-test-support`）：无业务语义的共享测试容器、清理和测试工具。
- `gnilc-auth`：认证与授权模块的 parent/aggregator。
- `gnilc-auth/gnilc-auth-core`（`gnilc-auth-core`）：访问决策、权限提供者以及可选 Servlet 认证/授权 adapter。
- `gnilc-auth/gnilc-auth-rbac`（`gnilc-auth-rbac`）：RBAC 实体、Mapper、服务、Controller、权限提供者和缓存行为。
- `fission-core`：Admin、Customer、内容、财务、图片、市场、支付、推荐、Setting、会话和提现等产品特定流程。
- `fission-bootstrap`：可执行应用和全应用集成边界。

## 授权核心

`authz` 由两个功能模块组成：授权和权限校验。权限校验从 `AccessDecision` 开始；它只判断已授予权限是否满足所需权限。授权负责围绕本次决策准备访问事实和权限集合。

第一层包含授权与权限校验核心 module：`AccessDecision`、`GrantedPermissionsProvider`、`RequiredPermissionsProvider`、`AccessContext`（`AccessEnvironment`、`AccessIdentity`、`AccessTarget`）、`Permission`、`AccessDenied` 和 `AccessDeniedHandler`。`AccessDenied` 是决策后的全局访问拒绝入口，`AccessDeniedHandler` 是默认 implementation 可使用的有序策略；二者都不参与权限校验。

第二层包含 adapter/helper seam：`AccessContextAdapter`、`AccessEnvironmentResolver`、`AccessIdentityResolver` 和 `AccessTargetResolver`。`AccessContextAdapter` 是执行环境进入 authz 的主 seam；环境、身份和目标 resolver 是 adapter 内部可组合的 helper seam，不是强依赖。

第三层包含两个互不强依赖的功能模块：负责准备访问事实并调用 `AccessDecision` 的环境入口 implementation，以及把 `AccessContext` 映射为权限集合的 concrete `GrantedPermissionsProvider` / `RequiredPermissionsProvider` implementation。它们依赖核心 interface，而不依赖彼此的 implementation。

`AccessDenied` 通过 `denied(AccessContext, AccessDeniedContext)` 执行 `AccessDecision` 返回 false 后的访问拒绝。`AccessDeniedContext` 承载执行环境拒绝数据，与授权事实 `AccessContext` 分离。默认 implementation 会收集有序的 `AccessDeniedHandler` 策略，并调用所有 `supports(context, deniedContext)` 返回 true 的 handler。没有支持者时按 no-op 处理。

## 可选 Servlet 认证

应用可以通过定义一个或多个 `ServletAuthenticationHandler` Bean 启用认证过滤器。没有 handler bean 时，认证过滤器不会注册。

多个 handler 按 Spring order 排序。不支持当前请求的 handler 会被跳过；如果没有任何 handler 支持当前请求，请求链继续执行，由授权规则决定匿名访问是否允许。认证失败会停止请求链，默认返回 401。授权失败仍保持独立，继续由现有访问拒绝处理路径负责。

## 响应体业务码

`R.code` 与 HTTP Status 相互独立，并且 `R` 本身不限制 code 的取值范围。HTTP 状态应从 transport response 读取，应用结果应从 JSON 响应体读取。内置 `ResponseCode` 当前约定：`0` 表示成功，`10000-19999` 表示通用业务/请求错误，`20000-29999` 表示认证、会话和授权错误。

## 环境要求

- JDK 17+
- Maven 3.8+

## 构建与测试

在仓库根目录使用以下跨平台 pnpm 命令：

```bash
pnpm dev:server
pnpm build:server
pnpm test:server
pnpm verify:server
```

Node runner `scripts/maven.mjs` 会优先在 macOS/Linux 使用 `mvnw`，在 Windows 使用 `mvnw.cmd`；如果项目没有 Maven Wrapper，则回退到 `PATH` 中的 `mvn`/`mvn.cmd`。

也可以在当前目录直接运行 Maven：

```bash
# Surefire 快速测试：*Test 和 *ControllerTest
mvn test

# 完整验证：Surefire 加 Failsafe *IT/*MapperIT/*CacheIT/*ApiIT
# Testcontainers MySQL 8 和 Redis 8 需要 Docker。
mvn verify

# 验证后构建整个 reactor
mvn clean package
```

## 分环境 S3 配置

S3 配置放在 `application-dev.yml` 和 `application-prod.yml` 的 `app.s3` 下，基础 `application.yml` 不包含 S3 配置。使用 `pnpm dev:server` 正常启动，或者在 IntelliJ IDEA 中直接运行或调试 `FissionBootApplication`。

Git 跟踪的 `application-dev.yml` 使用环境变量和非敏感开发占位值。数据库可通过 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` 覆盖；S3 使用对应的 `APP_S3_*` 变量，回调来源使用 `APP_PAYMENT_CALLBACK_BASE_URL`。不得把真实凭据写入跟踪文件，也不得把 `skip-worktree` 当成交付或安全边界。生产启动必须提供独立且完整的 endpoint、bucket、凭据和 public base URL，禁止复制开发值。

生产环境的 Customer 位置解析要求 `IP2LOCATION_DB_PATH` 指向可读的 IP2Location LITE DB3 IPv6 BIN。BIN 属于部署数据，不得提交到仓库；开发和测试环境可以不配置，此时仍记录 Client IP，但位置字段为空。

所有测试都放在所属模块的 `src/test` 下，不使用 `src/intg-test` source set。集成测试只使用一次性的 Testcontainers 服务，不使用 H2、本地服务或共享服务。测试命名、模块选择、数据清理和 HTTP 断言规则见必须遵循的[测试指南](../../docs/test/testing-guide.md)。

## 提交规范

提交信息应遵循项目规范：[.github/commit-convention.md](../../.github/commit-convention.md)。
