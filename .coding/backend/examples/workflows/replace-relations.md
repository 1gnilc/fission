# 工作流：完整替换关系

适用规则：`VAL-010`、`VAL-011`、`TXN-010` 至 `TXN-012`。

```java
@Transactional
public void replaceResourceAssignments(ResourceAssignmentDto dto) {
    Guard.input(dto != null, messages.get("module.assignment.required"));
    Guard.input(dto.getOwnerId() != null, messages.get("module.owner.selection.required"));

    OwnerBo owner = ownerService.getById(dto.getOwnerId());
    Guard.found(owner != null, messages.get("module.owner.notFound"));
    Guard.state(owner.isAssignmentsMutable(), messages.get("module.owner.assignments.conflict"));

    List<Long> requestedIds = dto.getResourceIds();
    Guard.input(requestedIds == null || requestedIds.stream().noneMatch(Objects::isNull),
            messages.get("module.resource.notFound"));
    Set<Long> newSet = requestedIds == null ? Set.of() : new HashSet<>(requestedIds);

    List<ResourceBo> selected = resourceService.listByIds(newSet);
    Guard.found(selected.size() == newSet.size(), messages.get("module.resource.notFound"));

    Set<Long> oldSet = relationQuery(dto.getOwnerId()).stream().collect(toSet());
    Set<Long> removeSet = difference(oldSet, newSet);
    Set<Long> addSet = difference(newSet, oldSet);

    if (!removeSet.isEmpty()) {
        removeRelations(dto.getOwnerId(), removeSet);
    }
    if (!addSet.isEmpty()) {
        saveBatch(toRelations(dto.getOwnerId(), addSet));
    }
    eventPublisher.publishEvent(new AssignmentsReplacedEvent(dto.getOwnerId()));
}
```

空集合表示清空全部关系。若 `null` 不允许表示清空，应在最开始拒绝，而不是让不同调用方得到不同结果。
