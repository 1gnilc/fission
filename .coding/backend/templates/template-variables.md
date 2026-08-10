# 模板变量

| 变量 | 含义 | 示例 |
|---|---|---|
| `{{basePackage}}` | 目标模块基础包 | `com.example.catalog` |
| `{{resourceName}}` | UpperCamelCase 单数资源名 | `CatalogItem` |
| `{{resourceVariable}}` | lowerCamelCase 单数变量名 | `catalogItem` |
| `{{resourceDisplayName}}` | 用于消息和注释的可读名称 | `catalog item` |
| `{{resourcePath}}` | API 资源路径 | `catalog/items` |
| `{{propertyPrefix}}` | 配置属性 kebab-case 前缀 | `catalog-item` |
| `{{tableName}}` | lower_snake_case 表名 | `catalog_item` |
| `{{messagePrefix}}` | 消息键前缀 | `catalog.item` |
| `{{idColumn}}` | 主键列名 | `id` |
| `{{mysqlImage}}` | 集成测试数据库镜像 | `mysql:8.4.0` |
| `{{redisImage}}` | 缓存测试镜像 | `redis:8-alpine` |

## 替换要求

- 替换后不得残留 `{{...}}`。
- 资源名称必须来自目标项目领域词汇表，遵循 `NAM-004`。
- 路由约定必须与目标 API 域一致，遵循 `API-005`。
- 消息前缀只用于模块本地化错误，不把错误分类编码进消息文本，遵循 `ERR-004`、`ERR-006`。
- 若目标项目没有某个模板依赖的统一能力，应先在其拥有边界提供一个实现，不能为每个模块复制一份。
