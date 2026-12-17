import type { CashBonusApi, PageResult } from '#/api';

import { mount } from '@vue/test-utils';
import { defineComponent } from 'vue';

import { getCurrentTimezone, setCurrentTimezone } from '@vben/utils';

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { read } from 'xlsx';

import { toParticipantQuery } from '../participants/data';
import { useCashBonusRecords } from '../records';
import { toRewardQuery, useRewardColumns } from '../rewards/data';

const runtime = vi.hoisted(() => ({
  confirm: vi.fn(),
  download: vi.fn(),
  error: vi.fn(),
}));

vi.mock('#/api', () => ({}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/utils', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@vben/utils')>()),
  downloadFileFromBlob: runtime.download,
}));
vi.mock('element-plus', async (importOriginal) => ({
  ...(await importOriginal<typeof import('element-plus')>()),
  ElMessage: { error: runtime.error },
  ElMessageBox: { confirm: runtime.confirm },
}));

const REWARD: CashBonusApi.Reward = {
  rewardId: '9223372036854775801',
  customerId: '9223372036854775802',
  phone: '08081234567',
  dialCode: '234',
  paidAmount: '12345678901234567.12',
  ledgerId: '9223372036854775803',
  joinedAt: '2026-12-14T23:30:00Z',
  paidAt: '2026-12-15T23:30:00Z',
};

function page(
  list: CashBonusApi.Reward[],
  currentPage = 1,
): PageResult<CashBonusApi.Reward> {
  return { currentPage, list, pageSize: 200, totalCount: 201, totalPage: 2 };
}

function mountRecords() {
  const loadPage =
    vi.fn<
      (
        query: CashBonusApi.RewardsQuery,
      ) => Promise<PageResult<CashBonusApi.Reward>>
    >();
  const loadExportPage = vi.fn<typeof loadPage>();
  const wrapper = mount(
    defineComponent({
      setup: () => useCashBonusRecords(loadPage, loadExportPage),
      template: '<div />',
    }),
  );
  return { wrapper, loadPage, loadExportPage };
}

let previousTimezone: string;

beforeEach(() => {
  vi.resetAllMocks();
  runtime.confirm.mockResolvedValue('confirm');
  previousTimezone = getCurrentTimezone();
  setCurrentTimezone('Africa/Lagos');
});

afterEach(() => setCurrentTimezone(previousTimezone));

describe('cash bonus record filters and Excel export', () => {
  it('keeps a zero VIP and translates an inclusive local time range to UTC at midnight', () => {
    expect(
      toParticipantQuery({
        vipLevel: 0,
        customerId: ' 9223372036854775802 ',
        phone: '  ',
        status: 'VIP',
        progress: 90,
        joinedRange: ['2026-12-16 00:00:00', '2026-12-16 23:59:59'],
      }),
    ).toEqual({
      vipLevel: 0,
      customerId: '9223372036854775802',
      phone: undefined,
      status: 'VIP',
      progress: 90,
      referralTier: undefined,
      joinedFrom: '2026-12-15T23:00:00.000Z',
      joinedTo: '2026-12-16T22:59:59.000Z',
    });
  });

  it('exports all matching pages using applied filters and preserves exact IDs and money', async () => {
    const { wrapper, loadPage, loadExportPage } = mountRecords();
    const secondReward = { ...REWARD, rewardId: '9223372036854775804' };
    loadPage.mockResolvedValueOnce(page([secondReward], 2));
    loadExportPage
      .mockResolvedValueOnce(page([REWARD]))
      .mockResolvedValueOnce(page([secondReward], 2));
    const filters = toRewardQuery({
      phone: ' 0808 ',
      minAmount: '12345678901234567.12',
      paidRange: ['2026-12-16 00:00:00'],
    });
    const gridPage = { currentPage: 2, pageSize: 20, total: 201 };
    await wrapper.vm.query(filters, gridPage);
    await wrapper.vm.exportMatches(
      'Payments',
      useRewardColumns('Africa/Lagos'),
    );

    expect(loadExportPage.mock.calls).toEqual([
      [
        {
          ...filters,
          phone: '0808',
          minAmount: '12345678901234567.12',
          paidFrom: '2026-12-15T23:00:00.000Z',
          currentPage: 1,
          pageSize: 200,
        },
      ],
      [{ ...filters, currentPage: 2, pageSize: 200 }],
    ]);
    expect(loadPage).toHaveBeenCalledExactlyOnceWith({
      ...filters,
      currentPage: 2,
      pageSize: 20,
    });
    const source: Blob | undefined = runtime.download.mock.calls[0]?.[0].source;
    if (!source) throw new Error('Expected an Excel download');
    const sheet = read(await source.arrayBuffer(), { type: 'array' }).Sheets
      .Payments;
    expect(sheet?.A2).toMatchObject({ t: 's', v: '9223372036854775801' });
    expect(sheet?.B2).toMatchObject({ t: 's', v: '9223372036854775802' });
    expect(sheet?.D2).toMatchObject({
      t: 's',
      v: '₦12,345,678,901,234,567.12',
    });
    expect(sheet?.E2).toMatchObject({ t: 's', v: '9223372036854775803' });
    expect(sheet?.G2).toMatchObject({ t: 's', v: '2026-12-16 00:30:00' });
    expect(sheet?.A3).toMatchObject({ t: 's', v: '9223372036854775804' });
    wrapper.unmount();
  });

  it('keeps applied filters when an export fails and permits a retry', async () => {
    const { wrapper, loadPage, loadExportPage } = mountRecords();
    loadPage.mockResolvedValueOnce(page([REWARD]));
    loadExportPage.mockRejectedValue(new Error('export service unavailable'));
    await wrapper.vm.query({ phone: '0808' }, { currentPage: 1, pageSize: 20 });
    await wrapper.vm.exportMatches(
      'Payments',
      useRewardColumns('Africa/Lagos'),
    );
    expect(runtime.error).toHaveBeenCalledExactlyOnceWith(
      'cash-bonus.export.failed',
    );
    expect(runtime.download).not.toHaveBeenCalled();

    loadExportPage.mockResolvedValue(page([REWARD], 1));
    await wrapper.vm.exportMatches(
      'Payments',
      useRewardColumns('Africa/Lagos'),
    );
    expect(loadExportPage).toHaveBeenLastCalledWith({
      phone: '0808',
      currentPage: 2,
      pageSize: 200,
    });
    expect(runtime.download).toHaveBeenCalledOnce();
    expect(runtime.error).toHaveBeenCalledOnce();
    wrapper.unmount();
  });
});
