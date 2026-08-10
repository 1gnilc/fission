# 工作流：完整更新与部分更新

## 完整更新

完整更新请求表达全部可写目标状态。可空字段未提交或反序列化为 `null` 时写入数据库 `NULL`。

```java
ResourceBo current = getRequired(dto.getResourceId());
ResourceBo candidate = copyIdentityAndSystemFields(current);
candidate.setName(normalize(dto.getName()));
candidate.setDescription(normalize(dto.getDescription())); // null 表示清空
validateCompleteCandidate(candidate);
updateById(candidate); // nullable 字段配置 ALWAYS update strategy
```

适用规则：`MDL-008`、`VAL-018`、`PER-009`、`TXN-006`。

## 部分更新

部分更新必须使用能区分“字段未出现”和“显式 null”的补丁协议，例如字段包装器或 JSON Merge Patch。

```java
ResourceBo current = getRequired(request.getResourceId());
ResourceBo candidate = copy(current);
if (request.getDescription().isPresent()) {
    candidate.setDescription(normalize(request.getDescription().value()));
}
validateCompleteCandidate(candidate);
updateById(candidate);
```

以下写法不构成可靠部分更新：

```java
copyNonNullProperties(dto, bo);
```

它无法表达显式清空，也容易无意跳过 `false`、零值或嵌套结构。若目标项目没有明确补丁协议，应选择完整更新。
