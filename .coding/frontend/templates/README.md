# 模板使用说明

模板用于建立符合规范的起点，不要求每个资源生成全部文件。遵循 `ENG-001`、`ENG-002`、`BND-008`：只有当前需求需要时才创建对应代码。

## 使用步骤

1. 阅读 [`template-variables.md`](template-variables.md) 并确定替换值。
2. 只选择当前能力需要的模板。
3. 将 `.tpl` 内容放到目标模块正确目录，并映射 `@/api`、`@/ui` 等语义导入到项目现有能力。
4. 替换全部 `__UPPER_SNAKE_CASE__` 占位符。
5. 删除不适用字段、组件、分支和注释，不保留占位代码。
6. 执行 [`../checklists/implementation-checklist.md`](../checklists/implementation-checklist.md)。

## 模板目录

- [`resource-api.ts.tpl`](resource-api.ts.tpl)：权威资源类型和派生 API 输入。
- [`resource-data.ts.tpl`](resource-data.ts.tpl)：搜索 Schema 和表格列。
- [`resource-list.vue.tpl`](resource-list.vue.tpl)：资源列表页编排。
- [`resource-form-drawer.vue.tpl`](resource-form-drawer.vue.tpl)：创建/编辑表单 Drawer。
- [`validation.ts.tpl`](validation.ts.tpl)：纯规范化和校验函数。
- [`workflow.test.ts.tpl`](workflow.test.ts.tpl)：失败保留输入和成功关闭测试骨架。

模板中的 `requestClient`、`useGrid`、`useForm`、`useDrawer`、`notify` 和 `t` 是语义角色。按 `ENG-005`、`GOV-008` 映射到目标项目唯一公共能力；语义参考 [`../examples/portable/support-contracts.md`](../examples/portable/support-contracts.md)。
