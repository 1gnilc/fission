import { flushPromises } from '@vue/test-utils';

import { describe, expect, it, vi } from 'vitest';

import DepositCompletion from '../deposit/components/completion.vue';
import DepositDetail from '../deposit/components/detail.vue';

// Install adapter fixtures before importing the workflows, independent of import sorting.
const { button, drawerOptions, mountDrawer, runtime } = await vi.hoisted(
  async () => import('./record-drawer-test-support'),
);

describe('deposit Drawer workflows', () => {
  it('queries and completes a Deposit inside one Drawer', async () => {
    runtime.drawerData = { principal: '100.00', transactionNo: 'DEP-1' };
    runtime.api.queryAdminDepositOrder.mockResolvedValueOnce({
      originalAmount: '100.00',
      paidAmount: '100.00',
      providerTransactionNo: 'PROVIDER-1',
      queriedAt: '2026-08-20T01:02:03Z',
      status: 'SUCCEEDED',
    });
    const wrapper = mountDrawer(DepositCompletion);
    await drawerOptions().onOpenChange(true);

    await button(wrapper, 'page.rbacCommon.search').trigger('click');
    await flushPromises();

    expect(wrapper.findAll('table')).toHaveLength(1);
    expect(wrapper.text()).toContain(
      'page.finance.collectionOrderStatuses.SUCCEEDED',
    );
    expect(wrapper.text()).toContain('PROVIDER-1');
    await wrapper.findAll('textarea')[1]?.setValue('Admin reason');
    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.queryAdminDepositOrder).toHaveBeenCalledWith('DEP-1');
    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledWith(
      'DEP-1',
      '100.00',
      'Admin reason',
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('validates Deposit completion and keeps a failed submission available for retry', async () => {
    runtime.drawerData = { principal: '100.00', transactionNo: 'DEP-1' };
    const wrapper = mountDrawer(DepositCompletion);
    const options = drawerOptions();
    await options.onOpenChange(true);

    await options.onConfirm();
    expect(runtime.api.completeAdminDeposit).not.toHaveBeenCalled();
    expect(wrapper.get('.finance-record-alert').text()).toContain(
      'page.finance.deposit.completeReasonInvalid',
    );

    await wrapper.findAll('textarea')[1]?.setValue('Admin reason');
    runtime.api.completeAdminDeposit.mockRejectedValueOnce(
      new Error('network'),
    );
    await expect(options.onConfirm()).rejects.toThrow('network');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('loads Deposit transaction data, callback logs, and payload in one Drawer', async () => {
    runtime.drawerData = { transactionNo: 'DEP-1' };
    runtime.api.getAdminDepositDetail.mockResolvedValueOnce({
      paymentTransactionId: 'COLLECTION-ATTEMPT',
    });
    runtime.api.getPaymentTransactionData.mockResolvedValueOnce({
      requestData: 'collection request',
      responseData: 'collection response',
    });
    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-1' }],
      totalCount: 1,
    });
    runtime.api.getProviderCallbackPayload.mockResolvedValueOnce({
      payload: 'callback payload',
    });
    const wrapper = mountDrawer(DepositDetail);
    await drawerOptions().onOpenChange(true);
    await flushPromises();

    await button(
      wrapper,
      'page.finance.paymentTransaction.clickToLoad',
    ).trigger('click');
    await button(
      wrapper,
      'page.finance.paymentTransaction.callbackLogs',
    ).trigger('click');
    await flushPromises();
    await button(wrapper, 'page.finance.paymentTransaction.payload').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.api.getPaymentTransactionData).toHaveBeenCalledWith(
      'COLLECTION-ATTEMPT',
    );
    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'DEP-1',
    });
    expect(wrapper.text()).toContain('callback payload');
  });

  it('keeps Callback payloads isolated when requests finish out of order', async () => {
    runtime.drawerData = { transactionNo: 'DEP-1' };
    runtime.api.getAdminDepositDetail.mockResolvedValueOnce({
      paymentTransactionId: 'COLLECTION-ATTEMPT',
    });
    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-1' }, { id: 'LOG-2' }],
      totalCount: 2,
    });
    let resolveFirst: ((value: { payload: string }) => void) | undefined;
    runtime.api.getProviderCallbackPayload
      .mockImplementationOnce(
        () =>
          new Promise((resolve) => {
            resolveFirst = resolve;
          }),
      )
      .mockResolvedValueOnce({ payload: 'latest payload' });
    const wrapper = mountDrawer(DepositDetail);
    await drawerOptions().onOpenChange(true);
    await button(
      wrapper,
      'page.finance.paymentTransaction.callbackLogs',
    ).trigger('click');
    await flushPromises();
    const payloadButtons = wrapper
      .findAll('button')
      .filter(
        (item) => item.text() === 'page.finance.paymentTransaction.payload',
      );
    if (payloadButtons.length !== 2) throw new Error('Payload actions missing');

    await payloadButtons[0]?.trigger('click');
    await payloadButtons[1]?.trigger('click');
    await flushPromises();
    resolveFirst?.({ payload: 'stale payload' });
    await flushPromises();

    expect(runtime.api.getProviderCallbackPayload.mock.calls).toEqual([
      ['LOG-1'],
      ['LOG-2'],
    ]);
    expect(
      wrapper
        .findAll('.payment-evidence__payload-popover')
        .map((popover) => popover.text()),
    ).toEqual(['stale payload', 'latest payload']);
  });
});
