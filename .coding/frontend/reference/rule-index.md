# 规则索引

本文件只用于定位正式规则，不重新定义要求。规则正文以 `standard/` 为准。

| 前缀 | 主题 | 正文 |
| --- | --- | --- |
| `GOV` | 范围、等级和治理 | [`00`](../standard/00-scope-rule-levels-and-governance.md) |
| `ENG` | 最小实现、复用、单一事实来源和清理 | [`01`](../standard/01-engineering-principles.md) |
| `BND` | 页面、API、组件和目录边界 | [`02`](../standard/02-module-boundaries-and-file-organization.md) |
| `NAM` | 类型、文件、字段、函数、参数和常量命名 | [`03`](../standard/03-naming-imports-and-code-organization.md) |
| `COD` | 导入、注释、格式和代码顺序 | [`03`](../standard/03-naming-imports-and-code-organization.md) |
| `TYP` | TypeScript 类型、资源模型和空值 | [`04`](../standard/04-types-models-nullability-and-constants.md) |
| `CON` | 常量、值集合和默认值 | [`04`](../standard/04-types-models-nullability-and-constants.md) |
| `FUN` | 函数、参数和数据转换 | [`05`](../standard/05-functions-parameters-state-and-control-flow.md) |
| `STA` | 响应式状态和控制流 | [`05`](../standard/05-functions-parameters-state-and-control-flow.md) |
| `API` | API 资源、请求、分页和序列化 | [`06`](../standard/06-api-contracts-and-data-transformation.md) |
| `FRM` | 表单模型、Schema、提交和未保存保护 | [`07`](../standard/07-forms-validation-and-normalization.md) |
| `VAL` | 校验、规范化、条件字段和文件 | [`07`](../standard/07-forms-validation-and-normalization.md) |
| `ERR` | 错误责任和用户反馈 | [`08`](../standard/08-errors-feedback-and-async-lifecycle.md) |
| `ASY` | 锁定、Loading、竞态和资源清理 | [`08`](../standard/08-errors-feedback-and-async-lifecycle.md) |
| `PAG` | 页面编排和查询触发 | [`09`](../standard/09-pages-grids-drawers-and-components.md) |
| `GRD` | 搜索表单、表格和操作列 | [`09`](../standard/09-pages-grids-drawers-and-components.md) |
| `DRW` | Drawer/Dialog 合同 | [`09`](../standard/09-pages-grids-drawers-and-components.md) |
| `CMP` | 组件 Props、事件、插槽和复用 | [`09`](../standard/09-pages-grids-drawers-and-components.md) |
| `SEC` | 权限、敏感数据和危险操作 | [`10`](../standard/10-security-i18n-accessibility-and-styles.md) |
| `I18N` | 本地化资源和展示值 | [`10`](../standard/10-security-i18n-accessibility-and-styles.md) |
| `A11Y` | 语义、可访问名称和键盘操作 | [`10`](../standard/10-security-i18n-accessibility-and-styles.md) |
| `STY` | BEM、工具类、响应式和溢出 | [`10`](../standard/10-security-i18n-accessibility-and-styles.md) |
| `TST` | 测试分层和完成标准 | [`11`](../standard/11-testing-and-completion.md) |

## 常用场景

| 场景 | 主要规则 |
| --- | --- |
| 实现新功能或工具能力 | `ENG-001` 至 `ENG-008` |
| 创建新资源模块 | `BND-001` 至 `BND-017`、`TYP-006` 至 `TYP-011` |
| 定义 API 类型和请求 | `TYP-006` 至 `TYP-018`、`API-001` 至 `API-025` |
| 创建列表页 | `BND-001`、`PAG-001` 至 `PAG-003`、`GRD-001` 至 `GRD-010` |
| 创建 Drawer 表单 | `FRM-001` 至 `FRM-018`、`DRW-001` 至 `DRW-005` |
| 添加校验和规范化 | `VAL-001` 至 `VAL-015` |
| 处理请求失败 | `ERR-001` 至 `ERR-010`、`ASY-001` 至 `ASY-010` |
| 添加状态切换 | `GRD-008`、`ERR-005` 至 `ERR-007`、`TST-006` |
| 添加权限控制 | `SEC-001` 至 `SEC-007`、`TST-008` |
| 添加图标交互 | `CMP-007`、`A11Y-001` 至 `A11Y-007` |
| 编写或评审测试 | `TST-001` 至 `TST-024` |

## 按对象查找

| 对象           | 规则入口                                       |
| -------------- | ---------------------------------------------- |
| 文件和目录     | `BND-008` 至 `BND-010`、`NAM-009`              |
| 接口和类型别名 | `NAM-007`、`TYP-001` 至 `TYP-011`              |
| 字段和空值     | `NAM-005`、`NAM-006`、`TYP-012` 至 `TYP-018`   |
| 常量和值集合   | `NAM-017`、`NAM-018`、`CON-001` 至 `CON-006`   |
| 参数和返回值   | `NAM-014` 至 `NAM-016`、`FUN-001` 至 `FUN-014` |
| 函数和事件方法 | `NAM-012`、`NAM-013`、`FUN-001` 至 `FUN-011`   |
| 响应式变量     | `STA-001` 至 `STA-010`                         |
| API 函数       | `API-001` 至 `API-025`                         |
| 表单 Schema    | `FRM-001` 至 `FRM-009`、`VAL-001` 至 `VAL-014` |
| 异常和提示     | `ERR-001` 至 `ERR-014`                         |
| CSS 类         | `NAM-019`、`STY-001` 至 `STY-010`              |
