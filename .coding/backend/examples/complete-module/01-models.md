# 完整模块：模型

本例遵循 `NAM-005` 至 `NAM-010`、`TYP-001` 至 `TYP-022`、`MDL-001` 至 `MDL-019`。

## 枚举

```java
@Getter
public enum CatalogItemStatus {
    ENABLED("enabled"),
    DISABLED("disabled");

    @EnumValue
    @JsonValue
    private final String value;

    CatalogItemStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static CatalogItemStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(status -> status.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported catalog item status"));
    }
}
```

## BO

```java
@Data
@TableName("catalog_item")
public class CatalogItemBo {
    @TableId(type = IdType.AUTO)
    private Long id;

    @TableLogic
    private Boolean deleted;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Instant updateTime;

    private String code;

    private String name;

    private CatalogItemStatus status;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;
}
```

BO 只表达持久化字段。`deleted`、`version` 和审计时间不进入写入 DTO。

## 创建与完整更新 DTO

```java
@Data
public class CreateCatalogItemDto {
    private String code;
    private String name;
    private CatalogItemStatus status;
    private String description;
}

@Data
public class UpdateCatalogItemDto {
    private Long catalogItemId;
    private String code;
    private String name;
    private CatalogItemStatus status;
    private String description;
}
```

更新是完整更新：`description = null` 表示清空。若采用部分更新，应另建 `PatchCatalogItemDto` 并定义字段“未出现”和显式 `null` 的差异。

## 查询与分页 DTO

```java
@Data
public class CatalogItemQueryDto {
    private String code;
    private String name;
    private CatalogItemStatus status;
}

@Data
@EqualsAndHashCode(callSuper = true)
public class CatalogItemPageDto extends PageParams {
    private String code;
    private String name;
    private CatalogItemStatus status;
}
```

`PageParams` 是统一分页输入，负责安全默认值和最大页大小，不在每个模块重复定义。

## VO

```java
@Data
public class CatalogItemVo {
    private Long id;
    private String code;
    private String name;
    private CatalogItemStatus status;
    private String description;
    private Instant createTime;
    private Instant updateTime;
}
```

VO 不输出 `deleted` 和 `version`。ID 与时间按 `TYP-003`、`TYP-014` 的全局序列化合同输出。

## 事件

```java
@Getter
public final class CatalogItemChangedEvent {
    private final Long catalogItemId;
    private final Action action;

    public CatalogItemChangedEvent(Long catalogItemId, Action action) {
        this.catalogItemId = Objects.requireNonNull(catalogItemId, "catalogItemId");
        this.action = Objects.requireNonNull(action, "action");
    }

    public enum Action {
        CREATED,
        UPDATED,
        REMOVED
    }
}
```

事件只携带消费者计算影响范围所需的稳定 ID 和动作，不携带 BO 或无类型扩展字段。
