# 反例：持久化、事务与错误

## Java 注解 SQL

```java
@Select("select * from catalog_item where code = #{code}")
CatalogItemBo findByCode(String code);
```

自定义 SQL 应放 Mapper XML，参见 `PER-003`。

## 绕过 Service API

```java
return baseMapper.selectList(new QueryWrapper<>());
```

优先使用 `lambdaQuery()`；确需自定义 DAO 时显式注入，参见 `SVC-009`、`SVC-010`。

## 捕获后返回成功

```java
try {
    save(item);
} catch (Exception exception) {
    log.warn("Save failed", exception);
}
return true;
```

问题：隐藏失败并阻止事务回滚，违反 `ENG-017`、`ERR-016`、`TXN-005`。

## 返回内部异常消息

```java
@ExceptionHandler(Exception.class)
ApiResponse<Void> handle(Exception exception) {
    return ApiResponse.error("ERROR", exception.getMessage(), null);
}
```

问题：可能泄漏 SQL、路径、索引和外部响应。兜底响应使用通用消息并记录完整堆栈，参见 `ERR-008`、`ERR-011`。

## 事务提交前发送最终通知

```java
repository.save(item);
remoteNotifier.sendCreated(item.getId());
// 后续数据库写入失败并回滚，但远端已经收到成功通知。
```

不可逆通知应在提交后通过可靠消息执行，参见 `TXN-016`。
