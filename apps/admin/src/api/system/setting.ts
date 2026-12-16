import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace SettingApi {
  export const Weekdays = [
    'MONDAY',
    'TUESDAY',
    'WEDNESDAY',
    'THURSDAY',
    'FRIDAY',
    'SATURDAY',
    'SUNDAY',
  ] as const;

  export type Weekday = (typeof Weekdays)[number];

  export interface PaymentSetting {
    redirectOrigins: string;
  }

  export interface ReferralLevelSetting {
    level1Rate: string;
    level2Rate: string;
    level3Rate: string;
  }

  export interface RegSetting {
    normalRegistrationCountryCodes: string[];
    regGiftAmount: string;
  }

  export interface SettingLog {
    adminId: string;
    createTime: string;
    id: string;
    name: string;
    newValue: null | string;
    oldValue: null | string;
  }

  export interface CustomerSupportSettings {
    supportHours: string;
    telegramBotLink: null | string;
    telegramChannelLink: null | string;
    telegramSupportLink: null | string;
    thirdPartySupportScriptUrl: null | string;
  }

  export interface SettingLogQuery extends PageParams {
    adminId?: string;
    createTimeFrom?: string;
    createTimeTo?: string;
    name?: string;
  }

  export interface VipLevelRule {
    experienceThreshold: string;
    vipBonusRate: string;
    vipLevel: number;
  }

  export interface VipLevelSetting {
    rules: VipLevelRule[];
  }

  export interface WithdrawalSetting {
    dailyLimit: string;
    feeRate: string;
    maxAmount: string;
    minAmount: string;
    submissionEnd: string;
    submissionStart: string;
    submissionTimeZone: string;
    submissionWeekdays: Weekday[];
    submissionWindowEnabled: boolean;
  }

  export interface WorkSetting {
    allowedWeekdays: Weekday[];
    timeZone: string;
  }

  export type ReferralTier = 'DIAMOND' | 'GOLD' | 'PLATINUM' | 'REGULAR';

  export interface ReferralTierRule {
    rate: string;
    threshold: string;
    tier: ReferralTier;
  }

  export type ReferralTierRuleUpdate = Omit<ReferralTierRule, 'threshold'> & {
    threshold: number;
  };
}

export function getRegSetting() {
  return requestClient.post<SettingApi.RegSetting>('/setting/reg');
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

export function getPaymentSetting() {
  return requestClient.post<SettingApi.PaymentSetting>('/setting/payment');
}

export function updatePaymentSetting(data: SettingApi.PaymentSetting) {
  return requestClient.post<null>('/setting/payment/update', data);
}

export function getWithdrawalSetting() {
  return requestClient.post<SettingApi.WithdrawalSetting>(
    '/setting/withdrawal',
  );
}

export function updateWithdrawalSetting(data: SettingApi.WithdrawalSetting) {
  return requestClient.post<null>('/setting/withdrawal/update', data);
}

export function getWorkSetting() {
  return requestClient.post<SettingApi.WorkSetting>('/setting/work');
}

export function updateWorkSetting(data: SettingApi.WorkSetting) {
  return requestClient.post<null>('/setting/work/update', data);
}

export function getVipLevelSetting() {
  return requestClient.post<SettingApi.VipLevelSetting>('/setting/vip-level');
}

export function updateVipLevelSetting(data: SettingApi.VipLevelSetting) {
  return requestClient.post<null>('/setting/vip-level/update', data);
}

export function getReferralLevelSetting() {
  return requestClient.post<SettingApi.ReferralLevelSetting>(
    '/setting/referral-level',
  );
}

export function updateReferralLevelSetting(
  data: SettingApi.ReferralLevelSetting,
) {
  return requestClient.post<null>('/setting/referral-level/update', data);
}

export function getReferralTierRules() {
  return requestClient.post<SettingApi.ReferralTierRule[]>(
    '/referral-tier/rules',
  );
}

export function updateReferralTierRules(
  tiers: SettingApi.ReferralTierRuleUpdate[],
) {
  return requestClient.post<null>('/referral-tier/update', { tiers });
}

export function getCustomerSupportSettings() {
  return requestClient.post<SettingApi.CustomerSupportSettings>(
    '/setting/customer-support/query',
  );
}

export function updateCustomerSupportSettings(
  data: SettingApi.CustomerSupportSettings,
) {
  return requestClient.post<null>('/setting/customer-support/update', data);
}
