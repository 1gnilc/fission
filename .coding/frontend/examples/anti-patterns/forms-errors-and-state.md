# 反例：表单、错误与状态

## 保存失败仍关闭

```ts
try {
  await saveCatalogItem(values);
} catch {
  // ignored
}
emit('success');
await drawerApi.close();
```

问题：失败被伪装为成功并丢失输入。只有持久化成功后才能发事件和关闭，参见 `ERR-003`、`ERR-007`、`FRM-013`。

## 没有 `finally` 的提交锁

```ts
drawerApi.lock();
await saveCatalogItem(values);
drawerApi.unlock();
```

请求失败时永远锁定。必须在 `finally` 解锁，参见 `ASY-001`、`FRM-012`。

## 用 watcher 复制派生状态

```ts
const selectedCount = ref(0);
watch(selected, (values) => {
  selectedCount.value = values.length;
});
```

应使用计算值：

```ts
const selectedCount = computed(() => selected.value.length);
```

参见 `STA-001`、`STA-002`。

## 隐藏字段继续提交

```ts
if (values.kind === 'INLINE') {
  hideLinkField();
}
await saveCatalogItem(values); // link 仍包含上次输入。
```

控件隐藏不等于数据清空。应在候选对象中清理互斥字段，参见 `FRM-009`、`VAL-011`。

## 默认值掩盖缺失输入

```ts
await createCatalogItem({
  name: values.name ?? '',
  status: values.status ?? 'ACTIVE',
});
```

如果这些值不是规范默认，就把校验或模型缺陷伪装成有效请求。应先校验，并只从单一默认工厂取得确认默认，参见 `CON-003`、`VAL-013`。
