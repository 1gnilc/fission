# 类型、空值与序列化矩阵

| 概念 | Java 类型 | 空值合同 | JSON/数据库 | 规则 |
|---|---|---|---|---|
| 主键/关联 ID | `Long` | 请求中可缺失时为 `null` | 面向 JS 时 JSON 字符串 | `TYP-002`、`TYP-003` |
| 分页元数据 | `long`/`Long` | 输出必有 | JSON 数字 | `TYP-003` |
| 可空布尔字段 | `Boolean` | `null` 与真假分离 | JSON boolean/null | `TYP-001`、`TYP-004` |
| 内部必有判断 | `boolean` | 不可空 | JSON 合同另定 | `TYP-001` |
| 金额 | `BigDecimal` | 按业务合同 | `DECIMAL(p,s)` | `TYP-005` |
| 时间线时刻 | `Instant` | 按字段合同 | RFC 3339 UTC / `DATETIME(6)` | `TYP-014` |
| 纯日期 | `LocalDate` | 按字段合同 | ISO date / `DATE` | `TYP-015` |
| 地区日程 | `LocalDateTime` + `ZoneId` | Zone 必须明确 | 按地区语义存储 | `TYP-015`、`TYP-016` |
| 有序集合 | `List<T>` | 返回不为 `null` | JSON array | `TYP-007`、`TYP-010` |
| 唯一集合 | `Set<T>` | 返回不为 `null` | JSON 通常仍为 array | `TYP-007`、`TYP-010` |
| 可缺失返回 | `Optional<T>` | `empty` 表示不存在 | 不作为模型字段 | `TYP-009` |
| 稳定枚举 | 具体 enum | 可空按合同 | 显式稳定字符串值 | `TYP-019` |
| 开放协议对象 | `Map<String, Object>` | 按协议 | JSON object | `TYP-012` |
| 外部资源引用 | 稳定 key/ID | 按字段合同 | 保存 key，不保存临时 URL | `TYP-022`、`SEC-009` |

## 集合输入判断

| 输入 | 可选查询条件 | 完整关系替换 | 普通必选集合 |
|---|---|---|---|
| `null` | 表示不筛选或非法，合同需明确 | 应明确为非法或清空 | 非法 |
| 空集合 | 通常表示匹配空结果或不筛选，合同需明确 | 清空全部关系 | 非法或允许空操作 |
| 含 `null` | 非法 | 非法 | 非法 |
| 有重复 | 可去重但保留查询语义 | 去重后校验资源数 | 按是否有顺序语义决定 |

参见 `TYP-008`、`VAL-010` 至 `VAL-012`。
