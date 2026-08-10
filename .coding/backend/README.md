# Java Backend Coding Standard

本目录是一套可离线迁移的 Java 后端编码规范，适用于以下技术基线：

- Java 17 或更高版本
- Spring Boot 3
- MyBatis-Plus
- Lombok POJO
- JUnit 5、Mockito、AssertJ、MockMvc、Testcontainers

整套目录可以复制到其他项目。正文不依赖外部网页、原始项目源码、特定包名、特定业务模型或特定公共工具类。

## 阅读顺序

1. 从 [`standard/00-scope-rule-levels-and-governance.md`](standard/00-scope-rule-levels-and-governance.md) 了解适用范围和规则等级。
2. 按 `standard/` 中的编号顺序阅读正式规则。
3. 开发过程中使用 [`reference/rule-index.md`](reference/rule-index.md) 和各类矩阵快速查找规则。
4. 通过 `examples/` 查看完整调用链和常见反例。
5. 使用 `templates/` 创建新代码，并在交付前执行 `checklists/` 中的检查。

## 内容职责

- `standard/`：唯一规范来源。所有强制性要求均在此定义并拥有稳定规则编号。
- `reference/`：规则速查和选择矩阵，只引用正式规则，不产生新的要求。
- `examples/`：自包含的中性伪代码，展示规则如何组合成完整实现。
- `templates/`：使用离线占位符的代码、资源和测试模板。
- `checklists/`：按开发阶段组织的执行检查项。

## 离线约定

- 所有文档链接必须使用相对路径。
- 示例所需的响应、异常、消息解析和校验语义统一定义在
  [`examples/portable-support-contracts.md`](examples/portable-support-contracts.md)。
- 示例不得通过“参见某项目源码”代替代码内容。
- 模板使用 `.tpl` 后缀，避免被构建工具误认为当前项目源码。
- 迁移时应复制整个 `backend` 目录，保持内部相对路径不变。

## 规则维护

规则编号发布后不得复用。修改规则语义时更新 [`CHANGELOG.md`](CHANGELOG.md)；废弃规则时保留编号并标记替代规则，避免历史评审记录失去含义。
