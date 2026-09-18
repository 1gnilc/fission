import type { PageParams, PageResult } from '#/api/types';

import { isEmpty } from '@vben/utils';

import { requestClient } from '#/api/request';

export namespace AdminApi {
  /** 管理员身份资料；管理员记录 id 与授权主体 userId 分别定位 sys_admin 和 az_user，均与客户身份独立。 */
  export interface Admin {
    /** 管理员头像的受管图片对象键；未设置时省略。 */
    avatarObjectKey?: string;
    /** 管理员头像访问地址；未设置头像时省略。 */
    avatarUrl?: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 管理员简介；未设置时省略。 */
    desc?: string;
    /** 登录后的默认首页路径。 */
    homePath: string;
    /** 管理员记录 ID（sys_admin.id），以十进制字符串传输。 */
    id: string;
    /** 管理员显示昵称。 */
    nickname: string;
    /** 已分配的角色编码列表。 */
    roleCodes: string[];
    /** 管理员账户是否启用；未返回时省略。 */
    status?: boolean;
    /** 管理员授权主体 ID（az_user.id），与管理员记录 ID 不同；支付人工对账保存此身份。 */
    userId: string;
    /** 管理员登录名。 */
    username: string;
  }
}

export async function getAdminPage(
  params?: PageParams &
    Partial<Pick<AdminApi.Admin, 'nickname' | 'status' | 'username'>>,
) {
  return requestClient.post<PageResult<AdminApi.Admin>>(
    '/sys/admin/page',
    params,
  );
}

/** 管理员创建输入，增加初始登录密码，角色另行分配。 */
export async function createAdmin(
  data: {
    /** 新管理员的初始登录密码。 */
    password: string;
  } & Omit<
    AdminApi.Admin,
    'avatarUrl' | 'createTime' | 'id' | 'roleCodes' | 'userId'
  >,
) {
  return requestClient.post<null>('/sys/admin/create', data);
}

/** 指定管理员的资料更新输入；密码为空白、null 或省略时不替换现有密码。 */
export async function updateAdmin(
  data: {
      /** 可选的新登录密码；空白、null 或省略时由请求函数移除，不改密码。 */
      password?: null | string;
    } &
    Partial<
    Omit<
      AdminApi.Admin,
      'avatarUrl' | 'createTime' | 'id' | 'roleCodes' | 'userId'
    >
  > & Pick<AdminApi.Admin, 'id'>,
) {
  const { password, ...profile } = data;
  const requestData = isEmpty(password?.trim()) ? profile : data;

  return requestClient.post<null>('/sys/admin/update', requestData);
}

export async function saveAdminRoles(id: string, roleCodes: string[]) {
  return requestClient.post<null>('/sys/admin/roles/save', {
    id,
    roleCodes,
  });
}

export async function removeAdmin(id: string) {
  return requestClient.post<null>(
    `/sys/admin/remove/${encodeURIComponent(id)}`,
  );
}
