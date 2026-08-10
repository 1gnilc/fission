# 04. 类型、空值与序列化

## 基本类型与包装类型

`TYP-001 MUST` 可能缺失、来自数据库或来自请求的数值和布尔字段使用包装类型。只有内部计算值和明确必有的返回值使用基本类型。

`TYP-002 MUST` 数据库主键和关联 ID 统一使用 `Long`。公共 API 必须明确 ID 的 JSON 表示，不得依赖 Jackson 的环境默认值。

`TYP-003 MUST` 面向 JavaScript 客户端时，`Long` 标识符序列化为 JSON 字符串；分页的 `currentPage`、`pageSize`、`totalCount`、`totalPage` 序列化为 JSON 数字。

`TYP-004 MUST` `Boolean` 判断使用 `Boolean.TRUE.equals(value)` 或 `Boolean.FALSE.equals(value)`，不得对可空包装值自动拆箱。

`TYP-005 MUST` 金额、比例和需要确定十进制精度的数值使用 `BigDecimal`，并显式定义舍入模式和数据库精度。不得使用 `double` 表示金额。

## 空值合同

`TYP-006 MUST` 公共方法必须为每个可空参数和返回值定义语义。不得让调用方通过阅读实现猜测 `null` 是“不筛选”“不更新”“清空”还是“非法”。

`TYP-007 MUST` 集合返回值不得为 `null`；无结果返回 `List.of()`、`Set.of()` 或对应空集合。

`TYP-008 MUST` 集合输入必须区分“参数缺失”和“空集合”。关系完整替换中，空集合通常表示清空；若 `null` 也表示清空，必须在合同中明确。

`TYP-009 SHOULD` `Optional` 只用于表达可能缺失的返回值，不用于实体字段、DTO 字段或方法参数。

## 集合与泛型

`TYP-010 MUST` 需要顺序或允许重复时使用 `List`；需要唯一性时使用 `Set`；需要键查找时使用 `Map`。不得仅因调用方便随意转换语义。

`TYP-011 MUST` 公共类型必须声明具体泛型参数。禁止原始 `List`、`Map` 和无边界的类型逃逸。

`TYP-012 MUST` `Map<String, Object>` 只用于协议本身允许开放结构的边界。稳定业务模型必须定义具体类型。

`TYP-013 SHOULD` 返回集合时优先返回不可变快照或不暴露内部可变集合，避免调用方修改所有者状态。

## 时间类型

`TYP-014 MUST` 时间线上的时刻使用 `Instant`，JSON 使用 RFC 3339 UTC 表示，MySQL 使用 UTC 语义的 `DATETIME(6)`，数据库连接时区显式设为 UTC。

`TYP-015 MUST` 纯日期使用 `LocalDate`，纯本地时间使用 `LocalTime`，带地区规则的日程显式携带 `ZoneId`。不得把这些概念全部替换为 `Instant`。

`TYP-016 MUST` 时区转换只发生在展示或明确的地区业务边界。Service 和持久化层不得依赖机器默认时区。

`TYP-017 MUST` 审计时间不得被当作唯一排序键、幂等键或并发版本。需要稳定顺序时增加确定性次级键，需要并发控制时使用版本字段或锁。

## 字符串、枚举与公共模型

`TYP-018 MUST` 用户可见字符长度按 Unicode 码点计算，不得用 UTF-16 `String.length()` 冒充字符数。

`TYP-019 MUST` 枚举的数据库值和 JSON 值必须显式定义并保持稳定。解析器应处理空值，并对不支持的值产生可分类错误。

`TYP-020 MUST` 公共请求、响应和持久化模型使用普通 Lombok POJO，不使用 `public record`，以保持框架构造、访问器和序列化合同一致。

`TYP-021 MUST` 只有真实跨进程、缓存或框架边界需要 Java 序列化时才实现 `Serializable`；不得把它作为所有模型的默认装饰。

`TYP-022 MUST` 持久化稳定身份，不持久化可从配置或稳定身份派生的展示 URL、临时签名值或环境相关值。
