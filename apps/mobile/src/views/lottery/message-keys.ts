import type { LotteryApi } from '#/api/core/lottery';

export const lotteryProgressMessageKeys = {
  IN_PROGRESS: 'lottery.progress.IN_PROGRESS',
  NOT_STARTED: 'lottery.progress.NOT_STARTED',
  SETTLED: 'lottery.progress.SETTLED',
} as const satisfies Record<LotteryApi.ProgressStatus, string>;
