# 反例：命名、类型与模型

## 含糊名称

```java
class DataManager {
    Object process(Object data);
}
```

问题：无法判断资源、操作、空值和返回合同，违反 `NAM-002`、`NAM-012`、`TYP-011`。

```java
interface CatalogItemService {
    CatalogItemVo createCatalogItem(CreateCatalogItemDto dto);
}
```

## 直接暴露 BO

```java
@PostMapping("/create")
public CatalogItemBo create(@RequestBody CatalogItemBo item) {
    return catalogItemService.save(item);
}
```

问题：客户端可写审计、删除和系统字段，输出泄漏持久化模型，违反 `MDL-001` 至 `MDL-004`、`SEC-005`。

## 布尔和 ID 命名不一致

```java
private Long userID;
private Boolean notDisabled;
private List<Long> idsList;
```

应改为 `userId`、`enabled`、`resourceIds`，参见 `NAM-003`、`NAM-017`、`NAM-019`。

## 持久化可变展示值

```java
private String signedDownloadUrl;
```

短期签名 URL 会过期且随环境变化。应保存稳定对象键，并在输出边界派生 URL，参见 `TYP-022`、`SEC-009`、`SEC-010`。
