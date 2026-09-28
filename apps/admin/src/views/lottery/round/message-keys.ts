import type { LotteryApi } from '#/api';

export const lotteryProgressMessageKeys = {
  IN_PROGRESS: 'page.lottery.progressLabels.IN_PROGRESS',
  NOT_STARTED: 'page.lottery.progressLabels.NOT_STARTED',
  SETTLED: 'page.lottery.progressLabels.SETTLED',
} as const satisfies Record<LotteryApi.ProgressStatus, string>;

export const lotteryActivityMessageKeys = {
  DISABLED: 'page.lottery.activityLabels.DISABLED',
  ENABLED: 'page.lottery.activityLabels.ENABLED',
} as const satisfies Record<LotteryApi.ActivityStatus, string>;
