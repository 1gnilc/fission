import { requestClient } from '#/api/request';

export namespace StatisticsApi {
  export const Granularities = ['HOUR', 'DAY'] as const;

  export type Granularity = (typeof Granularities)[number];
  export type Amount = `${number}`;

  export interface OverviewQuery {
    from: string;
    to: string;
  }

  export interface Overview {
    currentOnlineCustomerCount: string;
    todayActiveCustomerCount: string;
    todayDepositAmount: Amount;
    todayDepositCustomerCount: string;
    todayFirstDepositCustomerCount: string;
    todayInvitedEverDepositedCustomerCount: string;
    todayInvitedRegistrationCustomerCount: string;
    todayDirectEverDepositedCustomerCount: string;
    todayDirectRegistrationCustomerCount: string;
    todayNewCustomerCount: string;
    todayWithdrawalAmount: Amount;
    todayWorkEarningAmount: Amount;
    totalCustomerCount: string;
    totalDepositAmount: Amount;
    totalDepositCustomerCount: string;
    totalInvitedEverDepositedCustomerCount: string;
    totalInvitedRegistrationCustomerCount: string;
    totalDirectEverDepositedCustomerCount: string;
    totalDirectRegistrationCustomerCount: string;
    totalWithdrawalAmount: Amount;
    totalWorkEarningAmount: Amount;
  }

  export interface RangeQuery extends OverviewQuery {
    granularity: Granularity;
    timezone: string;
  }

  export interface RangeSummary {
    invitedRegistrationCustomerCount: string;
    invitedEverDepositedCustomerCount: string;
    directRegistrationCustomerCount: string;
    directEverDepositedCustomerCount: string;
    activeCustomerCount: string;
    depositAmount: Amount;
    depositCustomerCount: string;
    firstDepositCustomerCount: string;
    newCustomerCount: string;
    withdrawalAmount: Amount;
  }

  export interface TrendPoint extends RangeSummary {
    bucketStart: string;
  }

  export interface Range {
    points: TrendPoint[];
    summary: RangeSummary;
  }
}

export function getStatisticsOverview(data: StatisticsApi.OverviewQuery) {
  return requestClient.post<StatisticsApi.Overview>(
    '/statistics/overview',
    data,
  );
}

export function getStatisticsRange(data: StatisticsApi.RangeQuery) {
  return requestClient.post<StatisticsApi.Range>('/statistics/range', data);
}
