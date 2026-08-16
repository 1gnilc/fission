import { ref } from 'vue';

import { describe, expect, it, vi } from 'vitest';

import { useColumns as useDepositAmountColumns } from '../deposit-amount/data';
import { useColumns as useDepositChannelColumns } from '../deposit-channel/data';
import {
  useCallbackColumns,
  useColumns as useDepositColumns,
  useGridFormSchema as useDepositFormSchema,
} from '../deposit/data';
import {
  useColumns as useLedgerColumns,
  useGridFormSchema as useLedgerFormSchema,
} from '../ledger/data';
import { useColumns as useReferralTierColumns } from '../referral-tier/data';
import { useColumns as useWithdrawalAmountColumns } from '../withdrawal-amount/data';
import { useColumns as useWithdrawalBankColumns } from '../withdrawal-bank/data';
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
        code: 'provider',
        createTime: '2026-08-01T00:00:00Z',
        gateway: 'https://gateway.example.test',
        id: '7',
        maxAmount: '100.00',
        minAmount: '1.00',
        name: 'provider',
        status: true,
        title: 'Provider',
      },
    ]);
    const schema = useDepositFormSchema(channels);
    const channelProps = schema.find(
      ({ fieldName }) => fieldName === 'channelId',
    )?.componentProps;

    expect(fields(schema)).toEqual([
      'txnId',
      'dialCode',
      'phone',
      'status',
      'source',
      'channelId',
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
      'txnId',
      'customerId',
      'channelTitle',
      'principal',
      'gift',
      'credit',
      'status',
      'source',
      'createTime',
      'operation',
    ]);
    expect(fields(useCallbackColumns())).toEqual([
      'createTime',
      'result',
      'httpStatus',
      'clientIp',
      'message',
      'operation',
    ]);
  });

  it('defines Withdrawal range filters, selection, columns, and action slot', () => {
    const schema = useWithdrawalFormSchema();

    expect(fields(schema)).toEqual([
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
        { value: 'REJECTED' },
        { value: 'PAID' },
      ],
    });
    const columns = useWithdrawalColumns();
    expect(columns?.[0]).toMatchObject({ type: 'checkbox' });
    expect(fields(columns)).toEqual([
      undefined,
      'id',
      'customerId',
      'withdrawalAccountId',
      'amount',
      'fee',
      'netAmount',
      'status',
      'createTime',
      'operation',
    ]);
    expect(
      columns?.find(({ field }) => field === 'withdrawalAccountId'),
    ).toMatchObject({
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
    expect(fields(useDepositChannelColumns())).toEqual([
      'id',
      'title',
      'name',
      'code',
      'minAmount',
      'maxAmount',
      'status',
      'updateTime',
      'operation',
    ]);
    expect(fields(useDepositAmountColumns())).toEqual([
      'id',
      'amount',
      'gift',
      'updateTime',
      'operation',
    ]);
    expect(fields(useWithdrawalBankColumns())).toEqual([
      'id',
      'name',
      'code',
      'status',
      'operation',
    ]);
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
