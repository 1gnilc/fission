# 模板使用说明

模板用于建立符合规范的起点，不是要求每个资源生成全部文件。遵循 `ENG-001`、`ENG-002`、`BND-007`：只有当前需求需要时才创建对应类型。

## 步骤

1. 阅读 [`template-variables.md`](template-variables.md) 并确定变量值。
2. 只选择当前能力需要的模板。
3. 把 `.tpl` 文件复制到目标模块的正确源码目录并替换全部占位符。
4. 删除不适用字段、注解、方法和注释，不保留占位代码。
5. 执行 [`../checklists/implementation-checklist.md`](../checklists/implementation-checklist.md)。

## 目录

- `java/`：生产 Java 类型。
- `resources/`：Mapper XML、消息资源和 DDL。
- `test/`：单元与集成测试骨架。

模板中的 `ApiResponse`、`Messages`、`Guard`、`PageParams`、`PageResult` 是语义占位类型。目标项目必须映射到自己的唯一公共能力；语义参考 [`../examples/portable-support-contracts.md`](../examples/portable-support-contracts.md)。

Mapper XML 中的 MyBatis DTD URI 是框架识别符，由 MyBatis 的类路径解析器处理，不是运行时必须访问的在线文档链接。
