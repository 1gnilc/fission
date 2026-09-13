import type { PaymentProvider } from '#/api/finance';

interface PaymentChannelSnapshot {
  appId: null | string;
  channelTitle: string;
  provider: PaymentProvider;
  providerChannelCode: null | string;
}

export function formatPaymentChannel(
  snapshot: PaymentChannelSnapshot,
  providerLabel: string,
): string {
  let executionIdentity: string | undefined;
  if (snapshot.provider === 'shpay') {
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

export function formatTransferAttemptChannel(
  snapshot: PaymentChannelSnapshot,
): string {
  const identity =
    snapshot.provider === 'shpay' && snapshot.appId
      ? `App ID ${snapshot.appId}`
      : snapshot.providerChannelCode || '-';
  return `${snapshot.channelTitle} · ${snapshot.provider} / ${identity}`;
}
