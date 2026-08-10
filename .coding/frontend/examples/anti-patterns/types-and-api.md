# 反例：类型与 API

## 每个端点复制一个接口

```ts
interface CreateCatalogItemRequest {
  description?: string;
  name: string;
  status: string;
}

interface UpdateCatalogItemRequest {
  description?: string;
  id: string;
  name?: string;
  status?: string;
}
```

问题：资源字段、状态值和更新语义出现多份来源。应定义一个权威 Resource，用 `Pick`、`Omit`、`Partial` 和字面量联合派生，参见 `TYP-006`、`TYP-011`、`API-013`、`API-014`。

## 用 `any` 穿过所有边界

```ts
async function save(values: any) {
  return requestClient.post<any>('/items/save', values as any);
}
```

问题：表单字段、只读字段、返回值和空值合同全部失效。应在表单和请求函数拥有边界声明类型，参见 `TYP-001` 至 `TYP-003`。

## 直接透传表格参数

```ts
async query(params, filters) {
  return getCatalogItemPage({ ...params, ...filters });
}
```

问题：框架内部参数可能进入 API，分页和筛选合同不可见。应显式映射允许字段，参见 `API-009`、`API-011`、`FUN-013`。

## 未编码路径

```ts
return requestClient.post(`/items/remove/${id}`);
```

动态路径段必须编码：

```ts
return requestClient.post(`/items/remove/${encodeURIComponent(id)}`);
```

参见 `API-018`。
