# 规则索引

本文件用于定位正式规则，不重新定义要求。规则正文以 `standard/` 为准。

| 前缀 | 主题 | 正文 |
|---|---|---|
| `GOV` | 范围、等级、治理 | [`00`](../standard/00-scope-rule-levels-and-governance.md) |
| `ENG` | 最小实现、单一事实来源、替换清理、现有能力复用 | [`01`](../standard/01-engineering-principles.md) |
| `BND` | 模块、包、依赖和适配器边界 | [`02`](../standard/02-module-boundaries-and-packages.md) |
| `NAM` | 类型、方法、字段、参数和常量命名 | [`03`](../standard/03-naming-conventions.md) |
| `TYP` | Java 类型、空值、时间和 JSON | [`04`](../standard/04-types-nullability-and-serialization.md) |
| `MDL` | BO、DTO、VO、事件和配置模型 | [`05`](../standard/05-model-design.md) |
| `API` | Controller、请求和响应合同 | [`06`](../standard/06-controller-and-api.md) |
| `SVC` | Service 接口与实现 | [`07`](../standard/07-service-and-implementation.md) |
| `VAL` | 规范化和业务校验 | [`08`](../standard/08-validation-and-normalization.md) |
| `ERR` | 异常、国际化和日志 | [`09`](../standard/09-exceptions-i18n-and-logging.md) |
| `PER` | MyBatis-Plus、Mapper XML 和 DDL | [`10`](../standard/10-persistence-and-mapping.md) |
| `TXN` | 事务、关系替换、幂等和并发 | [`11`](../standard/11-transactions-and-data-consistency.md) |
| `EVT` | 事件、缓存、锁和消息 | [`12`](../standard/12-events-cache-and-concurrency.md) |
| `CFG` | 构造器注入、Properties 和配置类 | [`13`](../standard/13-dependency-injection-and-configuration.md) |
| `SEC` | 授权、敏感数据和稳定外部身份 | [`14`](../standard/14-security-and-data-boundaries.md) |
| `COD` | 格式、注释和代码组织 | [`15`](../standard/15-comments-format-and-code-organization.md) |
| `TST` | 测试分层和完成标准 | [`16`](../standard/16-testing-and-completion.md) |

## 常用场景

| 场景 | 主要规则 |
|---|---|
| 实现新功能或工具能力 | `ENG-001` 至 `ENG-003`、`ENG-018` |
| 新增资源 CRUD | `MDL-001` 至 `MDL-018`、`API-001` 至 `API-018`、`SVC-006` 至 `SVC-017` |
| 创建或更新校验 | `VAL-004` 至 `VAL-019`、`ERR-001` 至 `ERR-009` |
| 完整更新可空字段 | `MDL-008`、`VAL-018`、`PER-009`、`TXN-006` |
| 多对多关系替换 | `VAL-010` 至 `VAL-012`、`TXN-010` 至 `TXN-012` |
| 逻辑删除和唯一字段 | `PER-010`、`PER-013`、`PER-014`、`TXN-007` |
| 事务后清缓存 | `TXN-016`、`EVT-004` 至 `EVT-006`、`EVT-011` 至 `EVT-013` |
| 时间与分页 JSON | `TYP-003`、`TYP-014` 至 `TYP-017`、`API-016` |
| 新增 Spring Bean | `CFG-001` 至 `CFG-015` |
| 编写或评审测试 | `TST-001` 至 `TST-020` |
