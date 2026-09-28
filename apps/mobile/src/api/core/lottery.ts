import type { PageResult } from './customer';

import { requestClient } from '#/api/request';

export namespace LotteryApi {
  export const PrizeTiers = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] as const;
  export type PrizeTier = (typeof PrizeTiers)[number];
  export const EntryResults = ['PENDING', 'WON', 'NOT_WON'] as const;
  export type EntryResult = (typeof EntryResults)[number];
  export const ProgressStatuses = [
    'NOT_STARTED',
    'IN_PROGRESS',
    'SETTLED',
  ] as const;
  export type ProgressStatus = (typeof ProgressStatuses)[number];
  export interface Prize {
    tier: PrizeTier;
    slotCount: number;
    amount: string;
  }
  export interface Entry {
    number: string;
    roundId: string;
    roundCode: string;
    drawTime: string;
    timeZone: string;
    createTime: string;
    progressStatus: ProgressStatus;
    tier: null | PrizeTier;
    amount: null | string;
  }
  export interface Activity {
    id: string;
    code: string;
    startTime: string;
    drawTime: string;
    timeZone: string;
    progressStatus: ProgressStatus;
    entryCount: string;
    prizes: Prize[];
  }
  export interface Winner {
    tier: PrizeTier;
    number: string;
    phone: string;
    amount: string;
  }
  export interface Published {
    id: string;
    code: string;
    drawTime: string;
    timeZone: string;
    winners: Winner[];
  }
  export interface EntryQuery {
    currentPage: number;
    pageSize: number;
    roundId?: string;
    history?: boolean;
    number?: string;
    result?: EntryResult;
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
