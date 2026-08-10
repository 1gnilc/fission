# 模板变量

Vue 模板自身使用 `{{ ... }}` 插值，因此代码模板采用 `__UPPER_SNAKE_CASE__` 占位符，避免与 Vue 语法冲突。

| 变量                         | 含义                      | 示例             |
| ---------------------------- | ------------------------- | ---------------- |
| `__RESOURCE_NAME__`          | UpperCamelCase 单数资源名 | `CatalogItem`    |
| `__RESOURCE_VARIABLE__`      | lowerCamelCase 单数变量名 | `catalogItem`    |
| `__RESOURCE_KEBAB__`         | kebab-case 资源名         | `catalog-item`   |
| `__RESOURCE_API_NAMESPACE__` | API 类型命名空间          | `CatalogItemApi` |
| `__API_BASE_PATH__`          | 目标 API 基础路径         | `/catalog/items` |
| `__MESSAGE_PREFIX__`         | 本地化消息键前缀          | `catalogItem`    |
| `__ACCESS_PREFIX__`          | 可选 UI 权限码前缀        | `catalog:item`   |

## 替换检查

- 替换后不残留 `__[A-Z0-9_]+__`（`TST-024`）。
- 资源名称来自目标项目领域词汇，遵循 `NAM-003`。
- API 路径遵循目标项目统一协议，遵循 `API-001` 至 `API-005`。
- 消息键属于目标应用本地化资源，遵循 `I18N-001`、`I18N-002`。
- 没有 UI 权限系统时删除访问码，不创建无效权限层，遵循 `GOV-014`、`SEC-001`。
- 模板字段仅为结构示例，必须替换为已确认的真实资源字段，遵循 `ENG-001`、`TST-024`。
