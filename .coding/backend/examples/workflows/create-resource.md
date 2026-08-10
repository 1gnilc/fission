# 工作流：创建资源

适用规则：`SVC-007`、`VAL-004`、`VAL-015`、`MDL-017`、`TXN-001`。

```text
Controller 解析 Create DTO
    -> Service 开启事务
    -> 校验 DTO 非空
    -> 规范化普通字符串
    -> 校验必填、格式、长度和范围
    -> 校验关联资源
    -> 预查唯一性以生成友好错误
    -> DTO 显式映射到新 BO
    -> 设置服务端维护默认值
    -> save(BO)，由数据库唯一约束保证并发正确性
    -> 发布 Created Event
    -> 返回生成 ID
```

```java
@Transactional
public Long createResource(CreateResourceDto dto) {
    Guard.input(dto != null, messages.get("module.resource.information.required"));
    normalizer.trimToNull(dto);
    validateCreate(dto);
    Guard.state(findByCode(dto.getCode()).isEmpty(), messages.get("module.resource.code.exists"));

    ResourceBo resource = toNewBo(dto);
    resource.setSystemManagedFlag(Boolean.FALSE);
    try {
        save(resource);
    } catch (DuplicateKeyException exception) {
        throw new BusinessConflictException(messages.get("module.resource.code.exists"), exception);
    }
    events.publishEvent(new ResourceChangedEvent(resource.getId(), Action.CREATED));
    return resource.getId();
}
```

禁止在 Controller 预查唯一性、从 DTO 复制系统字段、保存后再执行普通参数校验。
