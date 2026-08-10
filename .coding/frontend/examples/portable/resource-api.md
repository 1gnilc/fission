# 资源 API

该案例展示一个权威资源接口和从它派生的操作输入，遵循 `TYP-006` 至 `TYP-011`、`API-001` 至 `API-018`。

```ts
import type { PageParams, PageResult } from '@portable/contracts';

import { requestClient } from '@portable/contracts';

export namespace CatalogItemApi {
  export const Statuses = ['ACTIVE', 'INACTIVE'] as const;

  export interface CatalogItem {
    createTime: string;
    description?: null | string;
    id: string;
    name: string;
    status: (typeof Statuses)[number];
  }
}

type WritableCatalogItem = Omit<
  CatalogItemApi.CatalogItem,
  'createTime' | 'id'
>;

export function getCatalogItemPage(
  params?: PageParams &
    Partial<Pick<CatalogItemApi.CatalogItem, 'name' | 'status'>>,
) {
  return requestClient.post<PageResult<CatalogItemApi.CatalogItem>>(
    '/catalog/items/page',
    params,
  );
}

export function createCatalogItem(data: WritableCatalogItem) {
  return requestClient.post<CatalogItemApi.CatalogItem>(
    '/catalog/items/create',
    data,
  );
}

// 本例端点采用完整更新：提交身份和全部可写字段。
export function updateCatalogItem(
  data: WritableCatalogItem & Pick<CatalogItemApi.CatalogItem, 'id'>,
) {
  return requestClient.post<CatalogItemApi.CatalogItem>(
    '/catalog/items/update',
    data,
  );
}

export function removeCatalogItem(catalogItemId: string) {
  return requestClient.post<null>(
    `/catalog/items/remove/${encodeURIComponent(catalogItemId)}`,
  );
}
```

目标项目如果使用部分更新，应声明明确的补丁合同，不能把本例的完整更新参数随意改成全部可选，参见 `API-013`、`API-014`。
