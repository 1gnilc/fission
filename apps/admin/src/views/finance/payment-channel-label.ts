import type { PaymentProvider } from '#/api/finance';

/** 支付交易的历史渠道展示快照；用于区分 SHPay 应用与其他服务商渠道编码。 */
interface PaymentChannelSnapshot {
  /** SHPay 应用 ID；其他服务商为 null，使用字符串保留整数精度。 */
  appId: null | string;
  /** 支付交易创建时保存的渠道标题快照。 */
  channelTitle: string;
  /** 支付服务商协议标识。 */
  provider: PaymentProvider;
  /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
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
