# 命名矩阵

完整规则见 [`NAM-001` 至 `NAM-019`](../standard/03-naming-imports-and-code-organization.md)。

| 对象 | 格式 | 中性示例 | 规则 |
| --- | --- | --- | --- |
| 资源目录 | kebab-case 单数或项目统一形式 | `catalog-item/` | `NAM-003`、`NAM-009` |
| 页面入口 | `index.vue` | `catalog-item/index.vue` | `NAM-009` |
| 私有表单 | `modules/form.vue` | `catalog-item/modules/form.vue` | `NAM-009` |
| 共享组件文件 | kebab-case | `checklist-drawer.vue` | `NAM-009` |
| Vue 组件标识 | UpperCamelCase | `CatalogItemForm` | `NAM-001`、`NAM-009` |
| API 命名空间 | `<Resource>Api` | `CatalogItemApi` | `TYP-007` |
| API Resource | 资源名 | `CatalogItem` | `NAM-007` |
| Form Model | `<Resource>Form` | `CatalogItemForm` | `NAM-007` |
| Table Row Model | `<Resource>TableRow` | `CatalogItemTableRow` | `NAM-007` |
| 选项模型 | `<Resource>Option` | `CatalogItemOption` | `NAM-007` |
| Drawer 载荷 | `<Resource>DrawerData` | `CatalogItemDrawerData` | `NAM-007` |
| 组合式函数 | `use<Capability>` | `useCatalogItemGrid` | `NAM-012` |
| 工厂 | `create<Resource>Form` | `createCatalogItemForm` | `NAM-012` |
| 列表查询 | `get<Resource>List` | `getCatalogItemList` | `NAM-012`、`API-004` |
| 分页查询 | `get<Resource>Page` | `getCatalogItemPage` | `NAM-012`、`API-004` |
| 创建 | `create<Resource>` | `createCatalogItem` | `NAM-012`、`API-004` |
| 更新 | `update<Resource>` | `updateCatalogItem` | `NAM-012`、`API-004` |
| 删除 | `remove<Resource>` | `removeCatalogItem` | `NAM-012`、`API-004` |
| 事件函数 | `on<Action>` | `onEdit`、`onDelete` | `NAM-013` |
| 校验函数 | `validate<Subject>` | `validateCatalogItem` | `NAM-012` |
| 规范化函数 | `normalize<Subject>` | `normalizeSelection` | `NAM-012` |
| 布尔值 | 肯定语义 | `enabled`、`saved` | `NAM-005` |
| 单个 ID | `<resource>Id` | `catalogItemId` | `NAM-015` |
| ID 集合 | `<resource>Ids` | `catalogItemIds` | `NAM-006` |
| 集合 | 复数名词 | `catalogItems` | `NAM-006` |
| Map | `<value>By<key>` | `itemById` | `NAM-006` |
| 模块常量 | UPPER_SNAKE_CASE | `MAX_FILE_SIZE` | `NAM-017` |
| API 类型源集合 | UpperCamelCase 复数 | `Statuses` | `NAM-017`、`NAM-018` |
| 配置和映射 | lowerCamelCase | `statusTagTypes` | `NAM-017` |
| CSS Block | kebab-case | `catalog-item-form` | `NAM-019` |
| CSS Element | BEM | `catalog-item-form__field` | `NAM-019`、`STY-001` |
| CSS Modifier | BEM | `catalog-item-form__field--disabled` | `NAM-019`、`STY-001` |

## 参数词汇

| 参数       | 语义                       | 规则                 |
| ---------- | -------------------------- | -------------------- |
| `row`      | 当前表格资源行             | `NAM-014`            |
| `values`   | 当前表单值或候选状态       | `NAM-014`            |
| `data`     | API 请求体或已构造写入数据 | `NAM-014`            |
| `payload`  | 组件、事件或容器载荷       | `NAM-014`            |
| `event`    | DOM 或组件事件对象         | `NAM-014`            |
| `option`   | 单个候选选项               | `NAM-014`            |
| `selected` | 当前已选值集合             | `NAM-005`、`NAM-014` |
