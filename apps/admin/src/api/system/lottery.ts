import type { PageParams, PageResult } from '#/api/types';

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
    roundCode: string;
    drawTime: string;
    timeZone: string;
    createTime: string;
    progressStatus: ProgressStatus;
    tier: null | number;
    amount: null | string;
  }
  export const ActivityStatuses = ['ENABLED', 'DISABLED'] as const;
  export const PrizeTiers = Array.from({ length: 10 }, (_, index) => index + 1);
  export type ActivityStatus = (typeof ActivityStatuses)[number];
  export interface Round {
    id: string;
    code: string;
    startTime: string;
    drawTime: string;
    settledAt: null | string;
    progressStatus: ProgressStatus;
    activityStatus: ActivityStatus;
    virtualEntryCount: string;
  }
  export interface Winner {
    id: string;
    tier: number;
    number: string;
    customerId: null | string;
    dialCode: string;
    phone: string;
    amount: string;
  }
  export interface Detail extends Round {
    prizes: Prize[];
    winners: Winner[];
    actualEntryCount: string;
  }
  export interface Participant {
    customerId: string;
    dialCode: string;
    phone: string;
    entryCount: string;
  }
  export interface RoundInput {
    code: string;
    startTime: string;
    drawTime: string;
    virtualEntryCount: string;
    prizes: Prize[];
  }
  export interface RoundQuery extends PageParams {
    code?: string;
    progressStatus?: ProgressStatus;
    activityStatus?: ActivityStatus;
  }
  export interface WinnerInput {
    id?: string;
    tier: number;
    number?: string;
    customerId?: string;
    dialCode?: string;
    phone?: string;
  }
}
export function getLotteryRoundPage(query: LotteryApi.RoundQuery) {
  return requestClient.post<PageResult<LotteryApi.Round>>(
    '/lottery-admin/page',
    query,
  );
}
export function getLotteryRound(id: string) {
  return requestClient.post<LotteryApi.Detail>(
    `/lottery-admin/info/${encodeURIComponent(id)}`,
    {},
  );
}
export function createLotteryRound(input: LotteryApi.RoundInput) {
  return requestClient.post<string>('/lottery-admin/create', input);
}
export function updateLotteryRound(id: string, input: LotteryApi.RoundInput) {
  return requestClient.post<null>(
    `/lottery-admin/update/${encodeURIComponent(id)}`,
    input,
  );
}
export function setLotteryActivity(id: string, enabled: boolean) {
  return requestClient.post<null>(
    `/lottery-admin/${enabled ? 'enable' : 'disable'}/${encodeURIComponent(id)}`,
    {},
  );
}
export function saveLotteryWinners(
  id: string,
  winners: LotteryApi.WinnerInput[],
) {
  return requestClient.post<null>(
    `/lottery-admin/winners/${encodeURIComponent(id)}`,
    { winners },
  );
}
export function getLotteryParticipants(
  id: string,
  query: PageParams & { phone?: string },
) {
  return requestClient.post<PageResult<LotteryApi.Participant>>(
    `/lottery-admin/participants/${encodeURIComponent(id)}`,
    query,
  );
}
export function getLotteryNumbers(
  id: string,
  query: PageParams & { customerId: string },
) {
  return requestClient.post<PageResult<LotteryApi.Entry>>(
    `/lottery-admin/numbers/${encodeURIComponent(id)}`,
    query,
  );
}
