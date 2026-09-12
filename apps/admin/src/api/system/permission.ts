import { requestClient } from '#/api/request';

export namespace PermissionApi {
  export interface Permission {
    builtIn: boolean;
    code: string;
    createTime: string;
    id: string;
    name: string;
    publicAccess: boolean;
    remark: null | string;
    targetIdentifier: string;
    targetQualifier: null | string;
  }

  export type Input = Partial<Pick<Permission, 'remark' | 'targetQualifier'>> &
    Pick<Permission, 'code' | 'name' | 'publicAccess' | 'targetIdentifier'>;
}

export async function getPermissionList(
  params: Partial<
    Pick<
      PermissionApi.Permission,
      'code' | 'name' | 'publicAccess' | 'targetIdentifier' | 'targetQualifier'
    >
  > = {},
) {
  return requestClient.post<PermissionApi.Permission[]>(
    '/authz/permission/list',
    params,
  );
}

export async function createPermission(data: PermissionApi.Input) {
  return requestClient.post<null>('/authz/permission/create', data);
}

export async function updatePermission(
  data: PermissionApi.Input & Pick<PermissionApi.Permission, 'id'>,
) {
  return requestClient.post<null>('/authz/permission/update', data);
}

export async function removePermission(id: string) {
  return requestClient.post<null>(
    `/authz/permission/remove/${encodeURIComponent(id)}`,
  );
}
