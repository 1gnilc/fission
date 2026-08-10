# 工作流：删除资源

适用规则：`VAL-013`、`PER-014`、`TXN-007`、`TXN-008`、`EVT-004`。

```text
校验目标 ID
    -> 加载资源并校验存在性
    -> 校验资源状态允许删除
    -> 计算完整受影响资源和关系
    -> 在关系删除前记录事件推导所需 ID
    -> 释放逻辑删除资源占用的唯一值
    -> 删除关联关系
    -> 逻辑删除资源
    -> 发布 Removed Event
    -> 提交后清理缓存或通知外部系统
```

```java
@Transactional
public void removeResource(Long resourceId) {
    Guard.input(resourceId != null, messages.get("module.resource.selection.required"));
    ResourceBo resource = getById(resourceId);
    Guard.found(resource != null, messages.get("module.resource.remove.notFound"));
    Guard.state(canRemove(resource), messages.get("module.resource.remove.conflict"));

    List<Long> affectedOwnerIds = relationService.listOwnerIds(resourceId);
    resource.setCode(deletedCode(resource.getCode(), resource.getId()));
    updateById(resource);
    relationService.removeByResourceId(resourceId);
    removeById(resourceId);
    eventPublisher.publishEvent(new ResourceRemovedEvent(resourceId, affectedOwnerIds));
}
```

`deletedCode` 的最大长度必须与 DDL 容量一致。若数据库唯一索引已经将删除状态纳入唯一性，则不需要修改业务编码，但只能保留一条规范路径。
