import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { setCurrentTimezone } from '@vben/utils';

import { createPinia, setActivePinia } from 'pinia';
import { PullRefresh, List as VanList } from 'vant';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import LedgerView from '#/views/fund/ledger/index.vue';

const financeApi = vi.hoisted(() => ({
  continueDeposit: vi.fn(),
  getCustomerLedgerPage: vi.fn(),
  getDeposit: vi.fn(),
  getDepositPage: vi.fn(),
  getWithdrawal: vi.fn(),
  getWithdrawalPage: vi.fn(),
}));

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  ...financeApi,
}));

enableAutoUnmount(afterEach);

describe('ledger view', () => {
  beforeEach(() => setCurrentTimezone('Asia/Shanghai'));
  afterEach(() => setCurrentTimezone());

  it('loads unfiltered ledger records on the All tab', async () => {
    const wrapper = await mountView();

    expect(wrapper.get('.ledger-records').classes()).not.toContain(
      'ledger-records--embedded',
    );
    expect(wrapper.findComponent(VanList).props('loading')).toBe(true);
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(3);
    });
    expect(wrapper.findComponent(VanList).props('finished')).toBe(true);
    expect(financeApi.getCustomerLedgerPage).toHaveBeenCalledTimes(2);
    expect(wrapper.text()).toContain('注册赠送');
    expect(wrapper.text()).toContain('+₦1,000.00');
    expect(wrapper.text()).toContain('2026-08-14 16:00:00');
    const records = wrapper.findAll('.ledger-records__record');
    expect(records[2]?.text()).toContain('−₦1,000');
    expect(records[2]?.text()).not.toContain('−₦1,000.00');

    financeApi.getCustomerLedgerPage.mockResolvedValueOnce(
      page([
        {
          amount: '25.00',
          balanceAfter: '1025.00',
          balanceBefore: '1000.00',
          createTime: '2026-08-14T09:00:00Z',
          direction: 'INCOME',
          type: 'REFERRAL_LEVEL_REWARD',
        },
      ]),
    );
    wrapper.findComponent(PullRefresh).vm.$emit('refresh');
    await nextTick();
    expect(wrapper.findComponent(PullRefresh).props('modelValue')).toBe(true);
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(1);
    });
    expect(wrapper.findComponent(PullRefresh).props('modelValue')).toBe(false);
    expect(financeApi.getCustomerLedgerPage).toHaveBeenLastCalledWith({
      currentPage: 1,
      pageSize: 10,
    });
    expect(financeApi.getDepositPage).not.toHaveBeenCalled();
    expect(financeApi.getWithdrawalPage).not.toHaveBeenCalled();
  });

  it('filters the ledger by Cash Bonus using the keyboard', async () => {
    const wrapper = await mountView();
    await vi.waitFor(() =>
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(3),
    );
    financeApi.getCustomerLedgerPage.mockResolvedValueOnce(
      page([
        {
          amount: '1250000.00',
          balanceAfter: '1254000.00',
          balanceBefore: '4000.00',
          createTime: '2026-08-14T09:00:00Z',
          direction: 'INCOME',
          type: 'CASH_BONUS',
        },
      ]),
    );
    await wrapper
      .get('[role="tab"][aria-selected="true"]')
      .trigger('keydown', { key: 'ArrowRight' });
    await vi.waitFor(() =>
      expect(wrapper.get('.ledger-records__record').text()).toContain(
        '+₦1,250,000.00',
      ),
    );
    expect(wrapper.get('[role="tab"][aria-selected="true"]').text()).toBe(
      '现金活动奖励',
    );
    expect(financeApi.getCustomerLedgerPage).toHaveBeenLastCalledWith({
      currentPage: 1,
      pageSize: 10,
      type: 'CASH_BONUS',
    });
    expect(wrapper.text()).not.toContain('注册赠送');
  });

  async function mountView() {
    financeApi.getCustomerLedgerPage.mockReset();
    financeApi.continueDeposit.mockReset();
    financeApi.getDeposit.mockReset();
    financeApi.getWithdrawal.mockReset();
    financeApi.getCustomerLedgerPage
      .mockResolvedValueOnce(
        page(
          [
            {
              amount: '1000.00',
              balanceAfter: '1000.00',
              balanceBefore: '0.00',
              createTime: '2026-08-14T08:00:00Z',
              direction: 'INCOME',
              type: 'REGISTRATION_GIFT',
            },
            {
              amount: '3000.00',
              balanceAfter: '4000.00',
              balanceBefore: '1000.00',
              createTime: '2026-08-13T08:00:00Z',
              direction: 'INCOME',
              type: 'DEPOSIT',
            },
          ],
          1,
          2,
        ),
      )
      .mockResolvedValueOnce(
        page(
          [
            {
              amount: '1000.00',
              balanceAfter: '3000.00',
              balanceBefore: '4000.00',
              createTime: '2026-08-12T08:00:00Z',
              direction: 'EXPENSE',
              type: 'WITHDRAWAL_HOLD',
            },
          ],
          2,
          2,
        ),
      );
    financeApi.getDepositPage.mockReset().mockResolvedValue(page([]));
    financeApi.getWithdrawalPage
      .mockReset()
      .mockRejectedValueOnce(new Error('request failed'))
      .mockResolvedValue(page([]));
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: LedgerView, path: '/fund/ledger' }],
    });
    await router.push('/fund/ledger');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(LedgerView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
  }

  function page<T>(list: T[], currentPage = 1, totalPage = 1) {
    return {
      currentPage,
      list,
      pageSize: 10,
      totalCount: list.length,
      totalPage,
    };
  }
});
