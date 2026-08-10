# 校验与规范化

以下函数只使用 TypeScript 和标准 Web API，可完整离线阅读，遵循 `ENG-005`、`FUN-008`、`VAL-003` 至 `VAL-011`。

## 普通可选文本

```ts
export function normalizeOptionalText(value: string): null | string {
  const normalized = value.trim();
  return normalized ? normalized : null;
}
```

密码、令牌、签名和精确内容不得调用此函数，参见 `VAL-006`。

## Unicode code point 长度

```ts
export function hasAtMostCodePoints(value: string, maximum: number) {
  return Array.from(value).length <= maximum;
}
```

该函数按 Unicode code point 计数。若服务端合同按字节或 UTF-16 code unit 计数，必须换成相同口径，参见 `VAL-008`。

## HTTP URL

```ts
export function isHttpUrl(value: unknown) {
  try {
    const url = new URL(String(value));
    return (
      (url.protocol === 'http:' || url.protocol === 'https:') &&
      Boolean(url.hostname)
    );
  } catch {
    return false;
  }
}
```

此处捕获的是解析失败，并已转换为校验布尔结果，属于当前层可处理错误，参见 `ERR-002`。

## JSON 对象

```ts
export function parseJsonObject(value: string): null | Record<string, unknown> {
  try {
    const parsed: unknown = JSON.parse(value);
    if (!parsed || Array.isArray(parsed) || typeof parsed !== 'object') {
      return null;
    }
    return parsed as Record<string, unknown>;
  } catch {
    return null;
  }
}
```

断言只发生在通过运行时对象检查后的最小边界。若目标项目已使用 Schema 解析库，应直接用其 `safeParse` 等价能力，参见 `TYP-002`、`ENG-005`。

## 条件字段清理

```ts
interface DeliveryForm {
  kind: 'INLINE' | 'LINK';
  link: null | string;
  text: null | string;
}

export function normalizeDeliveryForm(values: DeliveryForm): DeliveryForm {
  return values.kind === 'LINK'
    ? { ...values, link: normalizeOptionalText(values.link ?? ''), text: null }
    : { ...values, link: null, text: normalizeOptionalText(values.text ?? '') };
}
```

隐藏控件的旧值不会随当前模式提交，参见 `FRM-009`、`VAL-011`。
