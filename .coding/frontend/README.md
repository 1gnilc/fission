# Vue TypeScript Admin Frontend Coding Standard

本目录是一套可离线迁移的管理端前端编码规范，适用于以下技术基线：

- TypeScript 严格类型检查
- Vue 3 Composition API 与 `<script setup lang="ts">`
- Schema 驱动的表单和数据表格
- 统一请求客户端、国际化、权限展示和组件库
- Vitest 与 Vue Test Utils

规范来自成熟管理端资源页面的稳定代码模式，但不依赖原始项目源码、业务名称、接口路径、权限码、路径别名或某个私有公共组件。迁移后可将语义合同映射到目标项目已有的表单、表格、请求、通知和抽屉能力。

## 阅读顺序

1. 阅读 [`standard/00-scope-rule-levels-and-governance.md`](standard/00-scope-rule-levels-and-governance.md) 确认适用范围和规则等级。
2. 按 `standard/` 编号顺序阅读正式规则。
3. 使用 [`reference/rule-index.md`](reference/rule-index.md) 和各矩阵定位规则。
4. 通过 [`examples/README.md`](examples/README.md) 查看完整、离线的中性案例和反例。
5. 按需使用 [`templates/README.md`](templates/README.md) 中的模板，并执行 `checklists/` 下的检查清单。

## 内容职责

- `standard/`：唯一规范来源，所有要求均拥有稳定规则编号。
- `reference/`：命名、类型、校验、错误和生命周期速查，只引用正式规则。
- `examples/`：自包含中性伪代码，包含其所需的最小支持合同。
- `templates/`：使用离线占位符的资源 API、页面、表单和测试模板。
- `checklists/`：按设计、实现、评审和完成阶段组织的检查项。

## 离线约定

- 内部文档使用相对链接（`GOV-015`）。
- 外部网页和原始项目源码只可作为可选来源，不承载必要结论（`GOV-016`）。
- 案例同时提供必要类型和行为合同（`GOV-017`）。
- 模板使用 `.tpl` 后缀，避免被源码工具链处理（`GOV-018`）。
- 迁移单元是整个 `frontend` 目录，内部相对路径保持不变（`GOV-019`）。

## 规则维护

规则编号按 `GOV-012` 维护：发布后不复用；修改语义时更新 [`CHANGELOG.md`](CHANGELOG.md)；废弃时保留编号并标记替代规则。
