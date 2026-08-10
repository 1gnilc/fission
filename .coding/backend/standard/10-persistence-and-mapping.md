# 10. 持久化与映射

## MyBatis-Plus 使用

`PER-001 MUST` Service 实现优先使用 MyBatis-Plus 服务级 API，遵循 `SVC-009` 和 `SVC-010`。

`PER-002 MUST` DAO 使用单数资源名并扩展 `BaseMapper<Bo>`。没有自定义方法时保持空接口，不添加无意义包装方法。

`PER-003 MUST` 自定义 SQL 放在 Mapper XML 资源中。不得把 SQL 写入 Mapper 注解或 Java 字符串。

`PER-004 MUST` Mapper XML 的 namespace 与 DAO 全限定名一致，语句 ID 与 DAO 方法名一致，参数使用明确 `@Param` 名称。

`PER-005 MUST` Lambda 查询条件只在值有效时启用。字符串条件应先完成规范化，避免把空白值带入查询。

`PER-006 MUST` 批量查询和写入使用集合 API，避免逐项查询、逐项插入和 N+1 调用。

## 表和字段映射

`PER-007 MUST` Java 字段使用 lowerCamelCase，数据库表列使用 lower_snake_case。保留字或非默认映射必须显式标注。

`PER-008 MUST` 主键生成策略、逻辑删除字段、自动填充字段和枚举映射必须显式配置并由集成测试验证。

`PER-009 MUST` 可空字段在完整更新时需要写入 `null`，必须配置明确更新策略。不得依赖 ORM 默认跳过 `null` 造成“无法清空”。

`PER-010 MUST` 业务字段长度上限不得超过数据库容量，并为内部删除后缀、协议前缀或编码扩展预留可证明空间。

`PER-011 MUST` 每个表列都应有说明存储含义的 DDL `COMMENT`，语言采用目标项目统一文档语言。

`PER-012 MUST` 时间线字段遵循 `TYP-014`；数据库连接、迁移字面量和测试数据都使用一致 UTC 语义。

`PER-013 MUST` 唯一性、外键语义和非空要求必须同时反映在数据库约束与 Service 错误处理上。不得只依赖应用预查。

## 删除与更新

`PER-014 MUST` 逻辑删除资源若具有唯一字段，删除流程必须按事务顺序释放唯一值或采用能与逻辑删除共存的唯一索引设计。

`PER-015 MUST` 更新操作明确区分完整更新和部分更新，并按 `MDL-008`、`VAL-018`、`PER-009` 处理空值。

`PER-016 MUST` 自定义递归、窗口函数、锁定查询或数据库特性必须写入 XML，并使用真实生产数据库版本进行测试。

`PER-017 MUST` Mapper 和 XML 不承担业务状态判断。SQL 可以保证原子条件，但失败后的业务解释由 Service 完成。

`PER-018 SHOULD` 查询只选择当前流程需要的列；关系 ID 查询应只选择 ID 并去重，避免加载完整 BO。
