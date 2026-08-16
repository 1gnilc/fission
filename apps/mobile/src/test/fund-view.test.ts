import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import FundView from '#/views/fund/index.vue';

const financeApi = vi.hoisted(() => ({
  getCustomerLedgerPage: vi.fn(),
  getDepositPage: vi.fn(),
  getWithdrawalPage: vi.fn(),
}));

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  ...financeApi,
}));

describe('fund view', () => {
  it('shows the account financial summary and fund navigation', async () => {
    const wrapper = await mountView();

    expect(wrapper.text()).toContain('-');
    expect(wrapper.findAll('.fund-page__summary-item')).toHaveLength(3);
    expect(wrapper.findAll('.fund-page__action')).toHaveLength(4);
    expect(wrapper.text()).toContain('账户余额');
    expect(wrapper.text()).toContain('₦0.00');
    expect(wrapper.text()).toContain('累计充值本金');
    expect(wrapper.text()).toContain('累计提现');
  });

  it('shows only ledger records in the Fund records section', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.ledger-records__tab')).toHaveLength(0);
    expect(wrapper.find('.ledger-records__filters').exists()).toBe(false);
    expect(wrapper.get('.ledger-records').classes()).toContain(
      'ledger-records--embedded',
    );
    await vi.waitFor(() => {
      expect(
        wrapper.findAll('.ledger-records__record').length,
      ).toBeGreaterThanOrEqual(3);
    });
    expect(wrapper.text()).toContain('注册赠送');
    expect(wrapper.text()).toContain('+₦1,000.00');
    expect(financeApi.getDepositPage).not.toHaveBeenCalled();
    expect(financeApi.getWithdrawalPage).not.toHaveBeenCalled();
  });

  it('opens the existing financial workflows', async () => {
    const wrapper = await mountView();
    const actions = wrapper.findAll('.fund-page__action');

    expect(actions.map((action) => action.attributes('href'))).toEqual([
      '/fund/deposit',
      '/fund/withdraw',
      '/my/bank-account',
      '/fund/ledger',
    ]);
  });

  it('shrinks long formatted amounts to keep totals visible', async () => {
    const wrapper = await mountView({
      balance: '99999.99',
      depositTotal: '100000.00',
      withdrawTotal: '100000000.00',
    });
    const values = wrapper.findAll('.fund-page__summary-value');

    expect(values.map((value) => value.text())).toEqual([
      '₦99,999.99',
      '₦100,000.00',
      '₦100,000,000.00',
    ]);
    expect(values[0]?.classes()).not.toContain(
      'fund-page__summary-value--compact',
    );
    expect(values[1]?.classes()).toContain('fund-page__summary-value--compact');
    expect(values[2]?.classes()).toContain(
      'fund-page__summary-value--condensed',
    );
  });

  async function mountView(amounts?: {
    balance: string;
    depositTotal: string;
    withdrawTotal: string;
  }) {
    financeApi.getCustomerLedgerPage.mockReset().mockResolvedValue(
      page([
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
        {
          amount: '1000.00',
          balanceAfter: '3000.00',
          balanceBefore: '4000.00',
          createTime: '2026-08-12T08:00:00Z',
          direction: 'EXPENSE',
          type: 'WITHDRAWAL_HOLD',
        },
      ]),
    );
    financeApi.getDepositPage.mockReset().mockResolvedValue(page([]));
    financeApi.getWithdrawalPage
      .mockReset()
      .mockRejectedValue(new Error('request failed'));
    const pinia = createPinia();
    setActivePinia(pinia);
    if (amounts) {
      useAuthStore().userInfo = {
        ...amounts,
        dialCode: '234',
        nickname: 'Amina',
        phone: '8012345678',
      };
    }
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: FundView, path: '/fund' },
        { component: { template: '<main />' }, path: '/fund/deposit' },
        { component: { template: '<main />' }, path: '/fund/withdraw' },
        { component: { template: '<main />' }, path: '/my/bank-account' },
        { component: { template: '<main />' }, path: '/fund/ledger' },
      ],
    });
    await router.push('/fund');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(FundView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });
  }

  function page<T>(list: T[]) {
    return {
      currentPage: 1,
      list,
      pageSize: 10,
      totalCount: list.length,
      totalPage: 1,
    };
  }
});
