import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import DepositRecordsView from '#/views/fund/deposit/records.vue';
import WithdrawalRecordsView from '#/views/fund/withdraw/records.vue';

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

const deposit = {
  canContinue: false,
  channelTitle: 'Mock channel',
  createTime: '2026-08-14T08:00:00Z',
  credit: '3100.00',
  gift: '100.00',
  paidAmount: '1250.50',
  principal: '3000.00',
  status: 'PAID' as const,
  transactionNo: 'PT20260814010203004000000',
};
const withdrawal = {
  accountHolder: 'Amina Bello',
  accountNumber: '5514790707925347',
  amount: '1000',
  bankName: 'Sterling Bank',
  createTime: '2026-08-14T08:00:00Z',
  fee: '250',
  id: '501',
  netAmount: '750',
  paymentBankId: '58',
  status: 'APPROVED' as const,
};

enableAutoUnmount(afterEach);

describe('finance record views', () => {
  beforeEach(() => {
    financeApi.continueDeposit.mockReset();
    financeApi.getCustomerLedgerPage.mockReset();
    financeApi.getDeposit.mockReset().mockResolvedValue(deposit);
    financeApi.getDepositPage.mockReset().mockResolvedValue(page([deposit]));
    financeApi.getWithdrawal.mockReset().mockResolvedValue(withdrawal);
    financeApi.getWithdrawalPage
      .mockReset()
      .mockResolvedValue(page([withdrawal]));
  });

  it('switches Deposit status with tabs and opens Deposit details', async () => {
    const wrapper = await mountView(
      DepositRecordsView,
      '/fund/deposit/records',
    );

    expect(wrapper.findAll('.ledger-records__tab')).toHaveLength(4);
    expect(financeApi.getDepositPage).toHaveBeenCalledWith(1, 10, undefined);
    expect(financeApi.getCustomerLedgerPage).not.toHaveBeenCalled();
    expect(
      wrapper.get('.ledger-records__deposit-amount--requested').text(),
    ).toContain('充值金额₦3,000.00');
    expect(
      wrapper.get('.ledger-records__deposit-amount--paid').text(),
    ).toContain('已支付金额₦1,250.50');

    await wrapper.findAll('.ledger-records__tab')[1]?.trigger('click');
    await vi.waitFor(() => {
      expect(financeApi.getDepositPage).toHaveBeenLastCalledWith(
        1,
        10,
        'PENDING',
      );
    });

    await wrapper.get('.ledger-records__record').trigger('click');
    await vi.waitFor(() => {
      expect(financeApi.getDeposit).toHaveBeenCalledWith(deposit.transactionNo);
    });
    expect(wrapper.text()).toContain('充值详情');
    expect(wrapper.text()).toContain(deposit.transactionNo);
  });

  it('switches Withdrawal status with tabs and opens Withdrawal details', async () => {
    const wrapper = await mountView(
      WithdrawalRecordsView,
      '/fund/withdraw/records',
    );

    const tabs = wrapper.findAll('.ledger-records__tab');
    expect(tabs.map((tab) => tab.text())).toEqual([
      '全部状态',
      '处理中',
      '已驳回',
      '已支付',
      '转账失败',
    ]);
    expect(financeApi.getWithdrawalPage).toHaveBeenCalledWith(1, 10, undefined);
    expect(financeApi.getCustomerLedgerPage).not.toHaveBeenCalled();

    await tabs[1]?.trigger('click');
    await vi.waitFor(() => {
      expect(financeApi.getWithdrawalPage).toHaveBeenLastCalledWith(1, 10, [
        'PENDING',
        'APPROVED',
        'TRANSFER_INITIATING',
        'TRANSFERRING',
        'TRANSFER_RETRY_PENDING',
      ]);
    });

    await tabs[4]?.trigger('click');
    await vi.waitFor(() => {
      expect(financeApi.getWithdrawalPage).toHaveBeenLastCalledWith(1, 10, [
        'TRANSFER_FAILED',
      ]);
    });

    await wrapper.get('.ledger-records__record').trigger('click');
    await vi.waitFor(() => {
      expect(financeApi.getWithdrawal).toHaveBeenCalledWith(withdrawal.id);
    });
    expect(wrapper.text()).toContain('提现详情');
    expect(wrapper.text()).toContain(withdrawal.accountNumber);
    expect(wrapper.get('.ledger-records__detail-list').text()).toContain(
      withdrawal.bankName,
    );
    expect(wrapper.get('.ledger-records__detail-list').text()).toContain(
      '处理中',
    );
    expect(wrapper.text()).toContain('₦1,000');
    expect(wrapper.text()).not.toContain('₦1,000.00');
    expect(wrapper.text()).toContain('您的提现正在处理中。');
    expect(wrapper.get('.ledger-records__detail-list').text()).not.toContain(
      '已通过',
    );
  });

  async function mountView(component: typeof DepositRecordsView, path: string) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          component: DepositRecordsView,
          name: 'deposit-records',
          path: '/fund/deposit/records',
        },
        {
          component: WithdrawalRecordsView,
          name: 'withdraw-records',
          path: '/fund/withdraw/records',
        },
        {
          component: { template: '<main />' },
          name: 'deposit',
          path: '/fund/deposit',
        },
      ],
    });
    await router.push(path);
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(component, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true, teleport: true },
      },
    });
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(1);
    });
    return wrapper;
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
