# 03. 命名、导入与代码组织

## 通用命名

`NAM-001 MUST` TypeScript 类型、接口、Vue 组件使用 `UpperCamelCase`；变量、参数、字段和函数使用 `lowerCamelCase`；真正的模块常量使用 `UPPER_SNAKE_CASE`。

`NAM-002 MUST` 名称表达职责、领域语义或用户动作，不得使用 `data1`、`temp`、`obj`、`handleIt`、`commonUtil` 等含糊名称。

`NAM-003 MUST` 使用目标项目的规范领域词汇，并在 API、页面、组件、字段、消息键和测试中保持同一拼写。

`NAM-004 MUST` 缩写只使用目标项目已经确定的规范形式。不得在同一代码域混用 `identifier`/`id`、`internationalization`/`i18n` 等多个形式。

`NAM-005 MUST` 布尔名称使用肯定语义，如 `enabled`、`editing`、`saved`、`hasChanges`。避免需要双重否定才能理解的名称。

`NAM-006 MUST` 集合使用复数名词，单个资源使用单数名词，ID 集合使用 `<resource>Ids`，映射使用 `<value>By<key>`。

## 类型和组件

`NAM-007 MUST` API 资源类型使用资源名，如 `CatalogItem`；表单、表格行、选项和组件载荷分别使用 `CatalogItemForm`、`CatalogItemTableRow`、`CatalogItemOption`、`CatalogItemDrawerData`。

`NAM-008 MUST` 不得给每个端点创建 `CreateXxxRequest`、`UpdateXxxRequest` 等近似接口；优先从权威资源类型派生。只有合同具有独立语义且无法清晰派生时才命名独立类型。

`NAM-009 SHOULD` 资源目录和共享组件文件使用 kebab-case；页面入口使用 `index.vue`，页面私有表单使用 `modules/form.vue`，导入后的组件标识使用 `UpperCamelCase`。

`NAM-010 MUST` Vue 组件事件使用已发生的结果或明确动作，如 `success`、`change`、`remove`；不得使用含糊的 `done`、`action`。

`NAM-011 MUST` 插槽名表达展示位置或字段语义，如 `toolbar-tools`、`status`、`action`；不得用实现顺序命名为 `slot1`。

## 函数和参数

`NAM-012 MUST` 组合式函数使用 `use` 前缀；工厂使用 `create`；查询使用 `get`/`list`；保存使用 `save`；删除使用 `remove`；校验、规范化、解析和决策分别使用 `validate`、`normalize`、`parse`、`resolve`。

`NAM-013 MUST` UI 事件处理函数使用 `on<Action>`，如 `onCreate`、`onEdit`、`onDelete`、`onStatusChange`。可复用领域操作不使用 `on` 前缀。

`NAM-014 MUST` 参数名称表达角色：表格资源用 `row`，表单状态用 `values`，请求体用 `data`，组件输入用 `payload`，事件对象用 `event`，候选项用 `option`。

`NAM-015 MUST` 单个标识符使用 `<resource>Id` 或上下文明确的 `id`；跨资源函数不得用无法判断所属资源的多个 `id` 参数。

`NAM-016 SHOULD` 回调参数沿用框架合同的规范名称，并在边界处转换为领域名称，不通过 `_a`、`_b` 隐藏含义。确实未使用的框架参数可以使用 `_` 前缀。

## 常量和配置

`NAM-017 MUST` 模块私有的不可变限制和规范常量使用 `UPPER_SNAKE_CASE`；资源 API 命名空间公开的类型源值集合使用复数 `UpperCamelCase`；映射、Schema 和普通配置对象使用描述性 `lowerCamelCase`。

`NAM-018 MUST` 支持值集合以被分类概念的复数命名；从集合派生联合类型，避免集合和类型各自声明一套值。

`NAM-019 MUST` CSS 手写类使用 kebab-case BEM；TypeScript 标识符不得作为另一套 CSS 类命名约定。

## 导入和代码顺序

`COD-001 MUST` 仅用于类型的符号使用 `import type`，不得产生不必要的运行时依赖。

`COD-002 MUST` 导入由项目格式化和排序工具统一处理。没有工具时按类型导入、框架/外部依赖、项目公共模块、本地模块分组，并以空行分隔。

`COD-003 MUST` 不得手工维护与格式化工具冲突的对齐或排序，也不得通过关闭规则掩盖正常格式问题。

`COD-004 SHOULD` `<script setup>` 依次组织为类型导入、运行时导入、组件合同、类型、常量、响应式状态、Schema/配置、函数、组合式 API 初始化和生命周期注册；当依赖顺序要求提前声明时以可读性为准。

`COD-005 MUST` 注释只解释代码无法直接表达的约束、原因、生命周期或权衡，不叙述明显语句，不保存已删除实现。

`COD-006 MUST` 代码注释默认使用中文；规范技术名、协议名、API 名和无法准确翻译的术语保留规范形式。

`COD-007 SHOULD` 导出接口、复杂载荷和容易误用的公共函数使用简短 JSDoc 说明合同；私有直观函数不需要形式化注释。

`COD-008 MUST` 禁止无理由的 `eslint-disable`、`@ts-ignore` 或格式化忽略。必要例外必须缩小到最小范围并说明具体原因。
