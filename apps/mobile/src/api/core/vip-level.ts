import { requestClient } from '#/api/request';

export interface VipLevelRule {
  experienceThreshold: string;
  vipBonusRate: string;
  vipLevel: number;
}

export interface VipLevelProgress {
  nextVipLevel?: number;
  remainingExperience?: string;
  rules: VipLevelRule[];
  vipExperience: string;
  vipLevel: number;
}

export function getVipLevelProgress() {
  return requestClient.post<VipLevelProgress>('/vip-level/progress');
}
