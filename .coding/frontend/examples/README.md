# 离线案例

案例使用中性的 `CatalogItem` 资源解释结构，不代表目标项目的业务模型。所有案例需要的最小类型和框架角色都定义在本目录，不依赖原始项目源码或外部网页。

## 目录

- [`portable/support-contracts.md`](portable/support-contracts.md)：请求、表格、表单、抽屉、通知和本地化的最小语义合同。
- [`portable/resource-api.md`](portable/resource-api.md)：资源类型与派生 API 输入。
- [`portable/resource-data.md`](portable/resource-data.md)：搜索 Schema、列定义和穷尽映射。
- [`portable/resource-list.md`](portable/resource-list.md)：薄页面、分页映射、操作编排和刷新。
- [`portable/resource-form-drawer.md`](portable/resource-form-drawer.md)：表单初始化、校验、脏状态、提交和重试。
- [`portable/validation.md`](portable/validation.md)：规范化、条件字段、URL、JSON 和 Unicode 校验。
- [`portable/error-flow.md`](portable/error-flow.md)：统一错误、用户取消和独立副作用降级。
- [`portable/workflow-test.md`](portable/workflow-test.md)：可变表单工作流测试。
- `anti-patterns/`：类型、API、状态、异常和重复实现的反例。

## 使用方式

案例是可独立阅读的 TypeScript/Vue 风格伪代码。`@portable/*` 表示 [`portable/support-contracts.md`](portable/support-contracts.md) 中定义的语义角色，不是要求安装的包。迁移时把这些角色映射到目标项目已有能力，不要同时保留两套请求、表单、表格或通知基础设施。
