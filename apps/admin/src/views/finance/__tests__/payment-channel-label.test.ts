import { describe, expect, it } from 'vitest';

import {
  formatPaymentChannel,
  formatPaymentChannelTitleAndProvider,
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
          appId: 'app_xq',
          channelTitle: 'Primary',
          provider: 'xingqiupay',
          providerChannelCode: null,
        },
        'XingQiuPay',
      ),
    ).toBe('Primary - XingQiuPay (App ID app_xq)');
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
