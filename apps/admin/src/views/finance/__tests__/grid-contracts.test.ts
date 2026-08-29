import { ref } from 'vue';

import { describe, expect, it, vi } from 'vitest';

import { useColumns as useDepositAmountColumns } from '../deposit-amount/data';
import {
  useCallbackColumns,
  useColumns as useDepositColumns,
  useGridFormSchema as useDepositFormSchema,
} from '../deposit/data';
import {
  useColumns as useLedgerColumns,
  useGridFormSchema as useLedgerFormSchema,
} from '../ledger/data';
import {
  useColumns as usePaymentBankColumns,
  useGridFormSchema as usePaymentBankFormSchema,
} from '../payment-bank/data';
import { useColumns as usePaymentChannelColumns } from '../payment-channel/data';
import {
  useColumns as usePaymentTransactionColumns,
  useGridFormSchema as usePaymentTransactionFormSchema,
} from '../payment-transaction/data';
import { useColumns as useReferralTierColumns } from '../referral-tier/data';
import { useColumns as useWithdrawalAmountColumns } from '../withdrawal-amount/data';
import {
  useColumns as useWithdrawalColumns,
  useGridFormSchema as useWithdrawalFormSchema,
} from '../withdrawal/data';

vi.mock('#/locales', () => ({ $t: (key: string) => key }));

function fields(
  items: Array<{ field?: string; fieldName?: string }> | undefined,
) {
  return (items ?? []).map((item) => item.field ?? item.fieldName);
}

describe('finance grid contracts', () => {
  it('defines Deposit filters, dynamic channels, columns, and callback columns', () => {
    const channels = ref([
      {
        availableBalance: null,
        appId: null,
        collectionEndpoint: 'https://provider.example.test/collect',
        collectionOrderQueryEndpoint: null,
        enabled: true,
        id: '7',
        mchBalanceQueryEndpoint: null,
        mchId: 'merchant',
        priority: 0,
        provider: 'nekpay' as const,
        providerChannelCode: '520',
        title: 'Provider',
        transferEndpoint: 'https://provider.example.test/transfer',
        transferOrderQueryEndpoint: null,
      },
    ]);
    const schema = useDepositFormSchema(channels);
    const channelProps = schema.find(
      ({ fieldName }) => fieldName === 'paymentChannelId',
    )?.componentProps;

    expect(fields(schema)).toEqual([
      'transactionNo',
      'dialCode',
      'phone',
      'status',
      'source',
      'paymentChannelId',
      'principalMin',
      'principalMax',
      'createdRange',
      'paidRange',
    ]);
    expect(
      schema.find(({ fieldName }) => fieldName === 'createdRange')?.component,
    ).toBe('DateTimeRange');
    expect(
      schema.find(({ fieldName }) => fieldName === 'principalMin')?.component,
    ).toBe('Input');
    expect(
      schema.find(({ fieldName }) => fieldName === 'principalMin')
        ?.componentProps,
    ).toMatchObject({ type: 'number' });
    expect(
      schema.find(({ fieldName }) => fieldName === 'status')?.componentProps,
    ).toMatchObject({
      options: [
        { value: 'PENDING' },
        { value: 'PAID' },
        { value: 'CANCELLED' },
      ],
    });
    expect(
      schema.find(({ fieldName }) => fieldName === 'source')?.componentProps,
    ).toMatchObject({
      options: [{ value: 'PROVIDER' }, { value: 'ADMIN' }],
    });
    if (typeof channelProps !== 'function') {
      throw new TypeError('Channel options must be reactive');
    }
    expect(Reflect.apply(channelProps, undefined, [])).toMatchObject({
      options: [{ label: 'Provider', value: '7' }],
    });
    expect(fields(useDepositColumns())).toEqual([
      'transactionNo',
      'customerId',
      'channelTitle',
      'status',
      'principal',
      'gift',
      'paidAmount',
      'credit',
      'source',
      'createTime',
      'operation',
    ]);
    const callbackColumns = useCallbackColumns() ?? [];
    expect(fields(callbackColumns)).toEqual([
      'createTime',
      'result',
      'paymentType',
      'paymentSubTransactionId',
      'amount',
      'message',
    ]);
    expect(callbackColumns).toEqual([
      expect.objectContaining({
        field: 'createTime',
        formatter: 'formatDateTime',
      }),
      expect.objectContaining({
        field: 'result',
        slots: { default: 'callbackResult' },
      }),
      expect.objectContaining({
        field: 'paymentType',
        slots: { default: 'paymentResult' },
      }),
      expect.objectContaining({
        field: 'paymentSubTransactionId',
        slots: { default: 'paymentReferences' },
      }),
      expect.objectContaining({
        field: 'amount',
      }),
      expect.objectContaining({
        field: 'message',
        showOverflow: false,
        slots: { default: 'messageAndAction' },
      }),
    ]);
    expect(callbackColumns.map(({ width }) => width)).toEqual([
      '15%',
      '14%',
      '17%',
      '22%',
      '10%',
      '22%',
    ]);
  });

  it('defines Withdrawal range filters, selection, columns, and action slot', () => {
    const schema = useWithdrawalFormSchema();

    expect(fields(schema)).toEqual([
      'transactionNo',
      'dialCode',
      'phone',
      'status',
      'amountMin',
      'amountMax',
      'appliedRange',
      'reviewedRange',
      'paidRange',
    ]);
    expect(
      schema.find(({ fieldName }) => fieldName === 'appliedRange')?.component,
    ).toBe('DateTimeRange');
    expect(
      schema.find(({ fieldName }) => fieldName === 'amountMin')?.component,
    ).toBe('Input');
    expect(
      schema.find(({ fieldName }) => fieldName === 'amountMin')?.componentProps,
    ).toMatchObject({ type: 'number' });
    expect(
      schema.find(({ fieldName }) => fieldName === 'status')?.componentProps,
    ).toMatchObject({
      options: [
        { value: 'PENDING' },
        { value: 'APPROVED' },
        { value: 'TRANSFER_INITIATING' },
        { value: 'TRANSFERRING' },
        { value: 'TRANSFER_RETRY_PENDING' },
        { value: 'REJECTED' },
        { value: 'PAID' },
        { value: 'TRANSFER_FAILED' },
      ],
    });
    const columns = useWithdrawalColumns();
    expect(fields(columns)).toEqual([
      'id',
      'transactionNo',
      'customerId',
      'bankName',
      'status',
      'amount',
      'fee',
      'netAmount',
      'createTime',
      'operation',
    ]);
    expect(columns?.find(({ field }) => field === 'id')).toMatchObject({
      width: 80,
    });
    expect(columns?.find(({ field }) => field === 'operation')).toMatchObject({
      width: 200,
    });
    expect(columns?.find(({ field }) => field === 'bankName')).toMatchObject({
      showOverflow: false,
      slots: { default: 'bankAccount' },
    });
  });

  it('defines Ledger range filters and presentation slots', () => {
    const schema = useLedgerFormSchema();

    expect(fields(schema)).toEqual([
      'dialCode',
      'phone',
      'direction',
      'type',
      'amountMin',
      'amountMax',
      'createdRange',
    ]);
    expect(
      schema.find(({ fieldName }) => fieldName === 'createdRange')?.component,
    ).toBe('DateTimeRange');
    expect(
      schema.find(({ fieldName }) => fieldName === 'amountMin')?.component,
    ).toBe('Input');
    expect(
      schema.find(({ fieldName }) => fieldName === 'amountMin')?.componentProps,
    ).toMatchObject({ type: 'number' });
    expect(
      schema.find(({ fieldName }) => fieldName === 'direction')?.componentProps,
    ).toMatchObject({
      options: [{ value: 'INCOME' }, { value: 'EXPENSE' }],
    });
    expect(
      schema.find(({ fieldName }) => fieldName === 'type')?.componentProps,
    ).toMatchObject({
      options: [
        { value: 'COMPANY_REWARD' },
        { value: 'DEPOSIT' },
        { value: 'DEPOSIT_GIFT' },
        { value: 'WITHDRAWAL_HOLD' },
        { value: 'WITHDRAWAL_RELEASE' },
        { value: 'PENALTY' },
        { value: 'REGISTRATION_GIFT' },
        { value: 'WORK_EARNING' },
        { value: 'REFERRAL_LEVEL_REWARD' },
        { value: 'REFERRAL_TIER_REWARD' },
        { value: 'PRODUCT_PURCHASE' },
        { value: 'PRODUCT_EARNING_TRANSFER' },
      ],
    });
    expect(fields(useLedgerColumns())).toEqual([
      'id',
      'customerId',
      'type',
      'direction',
      'amount',
      'balanceBefore',
      'balanceAfter',
      'remark',
      'createTime',
    ]);
  });

  it('defines each finance option grid without unrelated columns', () => {
    expect(fields(usePaymentChannelColumns())).toEqual([
      'id',
      'title',
      'priority',
      'provider',
      'providerChannelCode',
      'mchId',
      'appId',
      'collectionEndpoint',
      'collectionOrderQueryEndpoint',
      'transferEndpoint',
      'transferOrderQueryEndpoint',
      'mchBalanceQueryEndpoint',
      'availableBalance',
      'enabled',
      'operation',
    ]);
    expect(fields(useDepositAmountColumns())).toEqual([
      'id',
      'amount',
      'gift',
      'updateTime',
      'operation',
    ]);
    expect(fields(usePaymentBankColumns())).toEqual([
      'id',
      'name',
      'symbol',
      'providerBankCodes',
      'enabled',
      'operation',
    ]);
    const providerBankCodesColumn = (usePaymentBankColumns() ?? []).find(
      ({ field }) => field === 'providerBankCodes',
    );
    expect(providerBankCodesColumn).toBeDefined();
    expect(providerBankCodesColumn).toMatchObject({
      minWidth: 260,
      showOverflow: false,
    });
    expect(fields(useWithdrawalAmountColumns())).toEqual([
      'id',
      'amount',
      'updateTime',
      'operation',
    ]);
    expect(
      (useDepositAmountColumns() ?? []).filter(({ field }) =>
        ['amount', 'gift'].includes(String(field)),
      ),
    ).toEqual([
      expect.objectContaining({ field: 'amount', minWidth: 180 }),
      expect.objectContaining({ field: 'gift', minWidth: 180 }),
    ]);
    expect(useWithdrawalAmountColumns()).toContainEqual(
      expect.objectContaining({ field: 'amount', minWidth: 240 }),
    );
  });

  it('defines independent Payment Bank filters and Payment Transaction diagnostics', () => {
    expect(fields(usePaymentBankFormSchema())).toEqual([
      'name',
      'symbol',
      'bankCode',
      'provider',
    ]);

    expect(fields(usePaymentTransactionFormSchema())).toEqual([
      'transactionNo',
      'providerTransactionNo',
      'type',
      'status',
      'provider',
      'initiatedRange',
    ]);
    expect(fields(usePaymentTransactionColumns())).toEqual([
      'transactionNo',
      'type',
      'refId',
      'operation',
      'amount',
      'status',
      'channelTitle',
      'providerTransactionNo',
      'initiatedAt',
      'createTime',
      'completionTime',
      'actions',
    ]);
    expect(
      (usePaymentTransactionColumns() ?? []).find(
        ({ field }) => field === 'channelTitle',
      ),
    ).toMatchObject({ slots: { default: 'paymentChannel' } });
  });

  it('defines editable Referral Tier columns through stable slots', () => {
    const columns = useReferralTierColumns();

    expect(fields(columns)).toEqual(['tier', 'threshold', 'rate']);
    expect(columns).toContainEqual(
      expect.objectContaining({
        field: 'tier',
        slots: { default: 'tier' },
      }),
    );
  });
});
