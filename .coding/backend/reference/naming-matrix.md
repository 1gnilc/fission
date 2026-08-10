# 命名矩阵

完整规则见 [`NAM-001` 至 `NAM-023`](../standard/03-naming-conventions.md)。

| 对象 | 格式 | 示例 | 规则 |
|---|---|---|---|
| 包 | 全小写、按领域责任 | `com.example.catalog.service` | `NAM-001`、`BND-008` |
| Controller | `<Resource>Controller` | `CatalogItemController` | `NAM-005` |
| Service | `<Resource>Service` | `CatalogItemService` | `NAM-005` |
| Service 实现 | `<Resource>ServiceImpl` | `CatalogItemServiceImpl` | `NAM-005` |
| DAO | 单数 `<Resource>Dao` | `CatalogItemDao` | `NAM-006` |
| BO | `<Resource>Bo` | `CatalogItemBo` | `NAM-007` |
| 创建 DTO | `Create<Resource>Dto` | `CreateCatalogItemDto` | `NAM-007`、`MDL-007` |
| 更新 DTO | `Update<Resource>Dto` | `UpdateCatalogItemDto` | `NAM-007`、`MDL-007` |
| 查询 DTO | `<Resource>QueryDto` | `CatalogItemQueryDto` | `NAM-008` |
| 分页 DTO | `<Resource>PageDto` | `CatalogItemPageDto` | `NAM-008` |
| VO | `<Resource>Vo` | `CatalogItemVo` | `NAM-007` |
| 枚举 | 被分类概念 | `CatalogItemStatus` | `NAM-009` |
| 事件 | 已发生的变化 | `CatalogItemChangedEvent` | `NAM-010`、`EVT-001` |
| 配置属性 | `<Capability>Properties` | `ObjectStorageProperties` | `NAM-011` |
| 配置类 | `<Capability>Configuration` | `ObjectStorageConfiguration` | `NAM-011` |
| 单个 ID | `<resource>Id` | `catalogItemId` | `NAM-017` |
| ID 集合 | `<resource>Ids` | `catalogItemIds` | `NAM-017` |
| 集合 | 复数名词 | `catalogItems` | `NAM-018` |
| Map | `<value>By<key>` | `itemById` | `NAM-018` |
| 布尔字段 | 肯定语义 | `enabled`、`builtIn` | `NAM-019` |
| 常量 | UPPER_SNAKE_CASE | `MAX_PAGE_SIZE` | `NAM-001`、`NAM-021` |

## 方法动词

| 语义 | 动词 | 典型合同 |
|---|---|---|
| 创建 | `create` | 成功返回 ID/VO，失败抛异常 |
| 完整更新 | `update` | 提交全部可写状态 |
| 部分更新 | `patch` 或明确业务动词 | 只处理补丁出现字段 |
| 删除 | `remove` | 校验后删除或逻辑删除 |
| 完整替换关系 | `replace` | 空集合表示清空 |
| 可缺失查询 | `find` | 返回 `Optional` 或项目规定可空合同 |
| 必须存在查询 | `getRequired` | 不存在时抛稳定业务异常 |
| 集合查询 | `list` | 无结果返回空集合 |
| 解析 | `parse` | 格式到结构化类型 |
| 决策 | `resolve` | 根据多个事实选择结果 |
| 加载 | `load` | 从外部源或缓存取得数据 |
| 校验 | `validate` | 无返回，失败抛异常 |
