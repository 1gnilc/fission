import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace SettingApi {
  export interface RegSetting {
    regGiftAmount: string;
  }

  export interface SettingLog {
    adminId: string;
    createTime: string;
    id: string;
    name: string;
    newValue: string;
    oldValue: string;
  }

  export interface SettingLogQuery extends PageParams {
    adminId?: string;
    createTimeFrom?: string;
    createTimeTo?: string;
    name?: string;
  }
}

export function getRegSetting() {
  return requestClient.get<SettingApi.RegSetting>('/setting/reg');
}

export function updateRegSetting(data: SettingApi.RegSetting) {
  return requestClient.post<null>('/setting/reg/update', data);
}

export function getSettingLogPage(params?: SettingApi.SettingLogQuery) {
  return requestClient.post<PageResult<SettingApi.SettingLog>>(
    '/setting/log/page',
    params,
  );
}
