import type { PageParams, PageResult } from '@/api/types';

import { requestClient } from '@/api/request';

export namespace __RESOURCE_API_NAMESPACE__ {
  export const Statuses = ['ACTIVE', 'INACTIVE'] as const;

  export interface __RESOURCE_NAME__ {
    createTime: string;
    description?: null | string;
    id: string;
    name: string;
    status: (typeof Statuses)[number];
  }
}

type Writable__RESOURCE_NAME__ = Omit<
  __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__,
  'createTime' | 'id'
>;

export function get__RESOURCE_NAME__Page(
  params?: PageParams &
    Partial<
      Pick<__RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__, 'name' | 'status'>
    >,
) {
  return requestClient.post<
    PageResult<__RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__>
  >('__API_BASE_PATH__/page', params);
}

export function create__RESOURCE_NAME__(data: Writable__RESOURCE_NAME__) {
  return requestClient.post<__RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__>(
    '__API_BASE_PATH__/create',
    data,
  );
}

export function update__RESOURCE_NAME__(
  data: Writable__RESOURCE_NAME__ &
    Pick<__RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__, 'id'>,
) {
  return requestClient.post<__RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__>(
    '__API_BASE_PATH__/update',
    data,
  );
}

export function remove__RESOURCE_NAME__(id: string) {
  return requestClient.post<null>(
    `__API_BASE_PATH__/remove/${encodeURIComponent(id)}`,
  );
}
