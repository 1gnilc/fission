import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { DropdownItem, PullRefresh, List as VanList } from 'vant';
import { describe, expect, it, vi } from 'vitest';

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

describe('ledger view', () => {
  it('loads balance records in pages and refreshes only that tab', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.ledger-records__tab')).toHaveLength(3);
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
  });

  it('keeps deposit empty and handles withdrawal error retry independently', async () => {
    const wrapper = await mountView();

    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(3);
    });

    await wrapper.findAll('.ledger-records__tab')[1]?.trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('暂无充值记录');
    });
    expect(wrapper.findAll('.ledger-records__record')).toHaveLength(0);
    expect(wrapper.findComponent(VanList).props('finished')).toBe(true);

    await wrapper.findAll('.ledger-records__tab')[2]?.trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.find('.van-list__error-text').exists()).toBe(true);
    });
    expect(wrapper.text()).toContain('加载失败，点击重试');
    expect(wrapper.text()).not.toContain('暂无提现记录');

    await wrapper.get('.van-list__error-text').trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('暂无提现记录');
    });
    expect(wrapper.findAll('.ledger-records__record')).toHaveLength(0);

    await wrapper.findAll('.ledger-records__tab')[0]?.trigger('click');
    expect(
      wrapper.findAll('.ledger-records__record').length,
    ).toBeGreaterThanOrEqual(3);
    expect(wrapper.text()).toContain('注册赠送');
  });

  it('filters Deposit history and opens the authoritative detail', async () => {
    const wrapper = await mountView();
    const deposit = {
      canContinue: false,
      channelTitle: 'Mock channel',
      createTime: '2026-08-14T08:00:00Z',
      credit: '3100.00',
      gift: '100.00',
      principal: '3000.00',
      status: 'PAID',
      txnId: 'PT20260814010203004000000',
    };
    financeApi.getDepositPage.mockResolvedValue(page([deposit]));
    financeApi.getDeposit.mockResolvedValue(deposit);

    await wrapper.findAll('.ledger-records__tab')[1]?.trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(1);
    });
    wrapper.findComponent(DropdownItem).vm.$emit('update:modelValue', 'PAID');
    await flushPromises();
    expect(financeApi.getDepositPage).toHaveBeenLastCalledWith(1, 10, 'PAID');

    await wrapper.get('.ledger-records__record').trigger('click');
    await vi.waitFor(() => {
      expect(financeApi.getDeposit).toHaveBeenCalledWith(deposit.txnId);
    });
    expect(wrapper.text()).toContain(deposit.txnId);
    expect(wrapper.text()).toContain('充值详情');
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
