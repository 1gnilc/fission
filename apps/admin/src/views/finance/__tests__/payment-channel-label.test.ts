import { describe, expect, it } from 'vitest';

import {
  formatPaymentChannel,
  formatPaymentChannelTitleAndProvider,
  formatTransferAttemptChannel,
} from '../payment-channel-label';

describe('payment Channel presentation', () => {
  it('shows only the title and provider in the Deposit list', () => {
    expect(
      formatPaymentChannelTitleAndProvider(
        {
          appId: 'app-7',
          channelTitle: 'Primary',
          provider: 'shpay',
          providerChannelCode: null,
        },
        'SHPay',
      ),
    ).toBe('Primary - SHPay');
  });

  it('shows the provider and its provider-specific execution identity', () => {
    expect(
      formatPaymentChannel(
        {
          appId: 'app-7',
          channelTitle: 'Primary',
          provider: 'shpay',
          providerChannelCode: null,
        },
        'SHPay',
      ),
    ).toBe('Primary - SHPay (App ID app-7)');
    expect(
      formatPaymentChannel(
        {
          appId: null,
          channelTitle: 'Primary',
          provider: 'nekpay',
          providerChannelCode: '520',
        },
        'NekPay',
      ),
    ).toBe('Primary - NekPay (520)');
  });
});

it('preserves the Withdrawal history channel fallback and punctuation', () => {
  const snapshot = {
    appId: null,
    channelTitle: 'Primary',
    provider: 'shpay' as const,
    providerChannelCode: '520',
  };
  expect(formatTransferAttemptChannel(snapshot)).toBe('Primary · shpay / 520');
  expect(formatTransferAttemptChannel({ ...snapshot, appId: 'app-1' })).toBe(
    'Primary · shpay / App ID app-1',
  );
  expect(
    formatTransferAttemptChannel({
      ...snapshot,
      provider: 'nekpay',
      providerChannelCode: null,
    }),
  ).toBe('Primary · nekpay / -');
});
