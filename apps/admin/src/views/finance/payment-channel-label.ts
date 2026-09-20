import type { FinanceApi } from '#/api';

interface PaymentChannelSnapshot {
  appId: null | string;
  channelTitle: string;
  provider: FinanceApi.PaymentProvider;
  providerChannelCode: null | string;
}

export function formatPaymentChannel(
  snapshot: PaymentChannelSnapshot,
  providerLabel: string,
): string {
  let executionIdentity: string | undefined;
  if (['shpay', 'xingqiupay'].includes(snapshot.provider)) {
    executionIdentity = snapshot.appId ? `App ID ${snapshot.appId}` : undefined;
  } else {
    executionIdentity = snapshot.providerChannelCode ?? undefined;
  }
  return executionIdentity
    ? `${snapshot.channelTitle} - ${providerLabel} (${executionIdentity})`
    : `${snapshot.channelTitle} - ${providerLabel}`;
}

export function formatPaymentChannelTitleAndProvider(
  snapshot: PaymentChannelSnapshot,
  providerLabel: string,
): string {
  return `${snapshot.channelTitle} - ${providerLabel}`;
}
