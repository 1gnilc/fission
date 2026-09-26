import type { PageResult } from './customer';

import { requestClient } from '#/api/request';

export namespace LotteryApi {
  export const ProgressStatuses = [
    'NOT_STARTED',
    'IN_PROGRESS',
    'SETTLED',
  ] as const;
  export type ProgressStatus = (typeof ProgressStatuses)[number];
  export interface Prize {
    tier: number;
    slotCount: number;
    amount: string;
  }
  export interface Entry {
    number: string;
    roundId: string;
    roundName: string;
    drawTime: string;
    createTime: string;
    progressStatus: ProgressStatus;
    tier: null | number;
    amount: null | string;
  }
  export interface Activity {
    id: string;
    name: string;
    startTime: string;
    drawTime: string;
    progressStatus: ProgressStatus;
    entryCount: string;
    prizes: Prize[];
  }
  export interface Winner {
    tier: number;
    number: string;
    phone: string;
    amount: string;
  }
  export interface Published {
    id: string;
    name: string;
    drawTime: string;
    winners: Winner[];
  }
  export interface EntryQuery {
    currentPage: number;
    pageSize: number;
    roundId?: string;
    history?: boolean;
  }
}
export function getLotteryActivity() {
  return requestClient.post<LotteryApi.Activity | null>('/lottery/current', {});
}
export function getLotteryPublished() {
  return requestClient.post<LotteryApi.Published | null>(
    '/lottery/published',
    {},
  );
}
export function getLotteryEntries(query: LotteryApi.EntryQuery) {
  return requestClient.post<PageResult<LotteryApi.Entry>>(
    '/lottery/my-entry/page',
    query,
  );
}
