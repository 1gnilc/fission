# 反例：Controller、Service 与校验

## Controller 承担业务流程

```java
@PostMapping("/remove/{id}")
@Transactional
public ApiResponse<Void> remove(@PathVariable Long id) {
    CatalogItemBo item = catalogItemDao.selectById(id);
    if (item == null) {
        return ApiResponse.success();
    }
    relationDao.deleteByItemId(id);
    catalogItemDao.deleteById(id);
    cache.clear();
    return ApiResponse.success();
}
```

问题：Controller 拥有事务、持久化、关系和缓存，并把不存在伪装成成功，违反 `API-001` 至 `API-004`、`ERR-016`、`TXN-001`。

## 字段注入

```java
@Service
class CatalogItemServiceImpl {
    @Autowired
    private CatalogItemDao catalogItemDao;
}
```

应使用构造器和 `private final`，参见 `CFG-001`。

## 校验 DTO、保存另一个值

```java
validate(dto);
CatalogItemBo item = converter.convert(dto); // 转换器再次 trim、默认和改写枚举。
save(item);
```

问题：校验值与落库值不同。应先构造同一个候选对象，然后规范化、校验并持久化，参见 `MDL-017`、`SVC-016`。

## 保存后校验

```java
save(item);
if (item.getName() == null) {
    throw new InvalidInputException("Name required");
}
```

普通输入错误应在任何写入前停止，参见 `VAL-002`、`VAL-005`。

## 手写现有依赖已经提供的能力

以下两种实现遵循相同功能合同：`null` 输入返回 `null`；删除 `Character.isWhitespace(char)` 识别的全部空白字符；使用 `Locale.ROOT` 转换为大写；其他字符保持不变。

反例手工实现了项目现有依赖已经提供的字符串处理能力：

```java
private String normalizeAccountNo(String accountNo) {
    if (accountNo == null) {
        return null;
    }

    StringBuilder normalized = new StringBuilder(accountNo.length());
    for (int index = 0; index < accountNo.length(); index++) {
        char character = accountNo.charAt(index);
        if (!Character.isWhitespace(character)) {
            normalized.append(character);
        }
    }

    return normalized.toString().toUpperCase(Locale.ROOT);
}
```

目标项目已经引入 Apache Commons Lang 时，应直接复用其等价能力：

```java
private String normalizeAccountNo(String accountNo) {
    return StringUtils.upperCase(
            StringUtils.deleteWhitespace(accountNo),
            Locale.ROOT);
}
```

两种实现对上述功能合同产生相同结果。推荐实现消除了重复循环和手工空值分支，且没有引入新依赖。若目标项目尚未引入 Apache Commons Lang，不得仅为这一次简单操作添加该依赖，应继续检索 JDK 或项目已有能力，参见 `ENG-018`。
