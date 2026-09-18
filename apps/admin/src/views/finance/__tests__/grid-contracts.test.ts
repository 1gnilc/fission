import { ref } from 'vue';

import { describe, expect, it, vi } from 'vitest';

import {
  useCallbackColumns,
  useGridFormSchema as useDepositFormSchema,
} from '../deposit/data';
import { useColumns as usePaymentChannelColumns } from '../payment-channel/data';
import { useColumns as usePaymentTransactionColumns } from '../payment-transaction/data';

vi.mock('#/locales', () => ({ $t: (key: string) => key }));

describe('finance grid contracts', () => {
  it('maps current Payment Channels into the Deposit filter', () => {
    const channel = {
      availableBalance: null,
      appId: null,
      collectionEndpoint: 'https://provider.example.test/collect',
      collectionOrderQueryEndpoint: null,
      enabled: true,
      id: '7',
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant',
      priority: 0,
      provider: 'nekpay' as const,
      providerChannelCode: '520',
      title: 'Provider',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    };
    const channels = ref([channel]);
    const componentProps = useDepositFormSchema(channels).find(
      ({ fieldName }) => fieldName === 'paymentChannelId',
    )?.componentProps;

    if (typeof componentProps !== 'function') {
      throw new TypeError('Payment Channel options must follow the input ref');
    }
    expect(Reflect.apply(componentProps, undefined, [])).toMatchObject({
      options: [{ label: 'Provider', value: '7' }],
    });

    channels.value = [{ ...channel, title: 'Renamed Provider' }];
    expect(Reflect.apply(componentProps, undefined, [])).toMatchObject({
      options: [{ label: 'Renamed Provider', value: '7' }],
    });
  });

  it('keeps write-only credentials outside the Payment Channel grid', () => {
    const fields = (usePaymentChannelColumns() ?? []).map(({ field }) => field);

    for (const secret of [
      'collectionOrderQuerySecret',
      'collectionSecret',
      'mchBalanceQuerySecret',
      'transferOrderQuerySecret',
      'transferSecret',
    ]) {
      expect(fields).not.toContain(secret);
    }
  });

  it('exposes the slots used for Payment Transaction diagnostics', () => {
    const callbackSlots = Object.fromEntries(
      (useCallbackColumns() ?? [])
        .filter(({ slots }) => slots?.default)
        .map(({ field, slots }) => [field, slots?.default]),
    );
    const transactionSlots = Object.fromEntries(
      (usePaymentTransactionColumns() ?? [])
        .filter(({ slots }) => slots?.default)
        .map(({ field, slots }) => [field, slots?.default]),
    );

    expect(callbackSlots).toMatchObject({
      message: 'messageAndAction',
      paymentSubTransactionId: 'paymentReferences',
      result: 'callbackResult',
    });
    expect(transactionSlots).toMatchObject({
      channelTitle: 'paymentChannel',
    });
  });
});
