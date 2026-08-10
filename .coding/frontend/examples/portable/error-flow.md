# 错误和异步流程

## 状态切换

组件协议要求成功返回 `true`，用户取消或请求失败返回 `false`。请求客户端已经负责显示服务端错误，页面只负责让开关回滚，遵循 `ERR-001` 至 `ERR-007`、`GRD-008`。

```ts
async function onStatusChange(nextStatus: boolean, row: CatalogItem) {
  try {
    await confirmAction(
      t('catalogItem.messages.statusConfirm', { name: row.name }),
      t('catalogItem.messages.statusTitle'),
    );
  } catch {
    return false;
  }

  try {
    await updateCatalogItem({
      description: row.description,
      id: row.id,
      name: row.name,
      status: nextStatus ? 'ACTIVE' : 'INACTIVE',
    });
    notify.success(t('catalogItem.messages.statusSuccess'));
    return true;
  } catch {
    // 请求边界已提示错误；当前层把失败转换为开关回滚协议。
    return false;
  }
}
```

## 独立后续副作用

主要保存和运行时刷新没有原子性合同。刷新失败时保留保存成功并提示警告，遵循 `ERR-008`、`ASY-004`。

```ts
await saveCatalogItem(data);
notify.success(t('catalogItem.messages.saveSuccess'));

try {
  await reloadRuntimeCatalog();
} catch {
  notify.warning(t('catalogItem.messages.runtimeReloadFailed'));
}
```

## 必须恢复的临时状态

```ts
drawerApi.lock();
try {
  await saveCatalogItem(data);
  emit('success');
  await drawerApi.close();
} finally {
  drawerApi.unlock();
}
```

不得增加 `catch {}`。如果当前层没有恢复决策，让统一请求边界处理并继续传播，参见 `ERR-002`、`ERR-003`。
