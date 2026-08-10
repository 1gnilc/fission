# 反例：重复实现已有能力

以下反例与推荐实现具有相同合同：去除重复字符串并按固定 `en-US` 排序规则排序，不修改原数组。

## 手写去重和排序

```ts
function normalizeSelection(values: string[]) {
  const result: string[] = [];
  for (const value of values) {
    if (!result.includes(value)) {
      result.push(value);
    }
  }
  result.sort((left, right) => left.localeCompare(right, 'en-US'));
  return result;
}
```

## 使用语言标准能力

```ts
function normalizeSelection(values: string[]) {
  return [...new Set(values)].toSorted((left, right) =>
    left.localeCompare(right, 'en-US'),
  );
}
```

两者不修改输入并产生相同规范结果。推荐实现直接复用 `Set` 和 `toSorted`，消除手写查重循环，也没有引入依赖，参见 `ENG-005`、`ENG-006`、`FUN-008`。

若目标运行时不支持 `toSorted`，应先使用项目已有 polyfill、构建目标能力或 `Array.from(new Set(values)).sort(...)`，不得仅为这一次操作新增依赖。
