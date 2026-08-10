# 工作流：事务、事件与缓存

适用规则：`TXN-002`、`TXN-016`、`EVT-004`、`EVT-011` 至 `EVT-013`。

## 基本模式

```java
@Transactional
public void updateResource(UpdateResourceDto dto) {
    ResourceBo resource = validateAndBuildCandidate(dto);
    updateById(resource);
    eventPublisher.publishEvent(new ResourceChangedEvent(resource.getId()));
}

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onResourceChanged(ResourceChangedEvent event) {
    cacheService.resetResource(event.getResourceId());
}
```

事务回滚时监听器不执行，测试必须分别验证提交和回滚。

## 需要缓存失败阻止数据库提交

当缓存删除失败必须阻止写入时，可以采用双删：

```text
事务内更新数据库
    -> 提交前首次删除缓存，失败则抛出异常回滚数据库
    -> 提交事务
    -> AFTER_COMMIT 再次删除，关闭事务期间旧值回填窗口
    -> 二次删除失败进入日志、重试或可靠消息
```

二次删除失败不会让已经提交的数据库“回滚”。不得在日志或响应中声称相反结果。

## 多实例边界

JVM 本地分段锁只能减少本实例缓存未命中时的重复加载。它不阻止另一实例并发回填旧值，因此文档和类型名称不得暗示分布式互斥。
