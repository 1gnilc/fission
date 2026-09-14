import type { WithdrawalApi } from '#/api/finance';

import { flushPromises } from '@vue/test-utils';

import { describe, expect, it, vi } from 'vitest';

import WithdrawalDetail from '../withdrawal/components/detail.vue';
import ReasonConfirmation from '../withdrawal/components/reason-confirmation.vue';
import Recipient from '../withdrawal/components/recipient.vue';
import Remark from '../withdrawal/components/remark.vue';
import TransferAcknowledgement from '../withdrawal/components/transfer-acknowledgement.vue';
import TransferInitiation from '../withdrawal/components/transfer-initiation.vue';
import TransferOrderQuery from '../withdrawal/components/transfer-order-query.vue';
import TransferReconciliation from '../withdrawal/components/transfer-reconciliation.vue';
import TransferRetry from '../withdrawal/components/transfer-retry.vue';

// Install adapter fixtures before importing the workflows, independent of import sorting.
const { button, drawerOptions, mountDrawer, runtime, withdrawal } =
  await vi.hoisted(async () => import('./record-drawer-test-support'));

describe('withdrawal Drawer workflows', () => {
  it('loads evidence independently for every Withdrawal Transfer Attempt', async () => {
    runtime.drawerData = { withdrawalId: 'WITH-1' };
    runtime.api.getAdminWithdrawalDetail.mockResolvedValueOnce({
      id: 'WITH-1',
      transactionNo: 'PT-CURRENT',
      transferAttempts: [
        { id: 'ATTEMPT-CURRENT', transactionNo: 'PT-CURRENT' },
        { id: 'ATTEMPT-OLD', transactionNo: 'PT-OLD' },
      ],
    });
    runtime.api.getPaymentTransactionData
      .mockResolvedValueOnce({
        requestData: 'current transfer request',
        responseData: 'current transfer response',
      })
      .mockResolvedValueOnce({
        requestData: 'old transfer request',
        responseData: 'old transfer response',
      });
    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-OLD' }],
      totalCount: 1,
    });
    runtime.api.getProviderCallbackPayload.mockResolvedValueOnce({
      payload: 'old callback payload',
    });
    const wrapper = mountDrawer(WithdrawalDetail);
    await drawerOptions().onOpenChange(true);
    await flushPromises();

    const dataButtons = wrapper
      .findAll('button')
      .filter(
        (item) => item.text() === 'page.finance.paymentTransaction.clickToLoad',
      );
    expect(dataButtons).toHaveLength(2);
    await dataButtons[0]?.trigger('click');
    await dataButtons[1]?.trigger('click');
    await flushPromises();

    const callbackButtons = wrapper
      .findAll('button')
      .filter(
        (item) =>
          item.text() === 'page.finance.paymentTransaction.callbackLogs',
      );
    expect(callbackButtons).toHaveLength(2);
    await callbackButtons[1]?.trigger('click');
    await flushPromises();
    await button(wrapper, 'page.finance.paymentTransaction.payload').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.api.getPaymentTransactionData.mock.calls).toEqual([
      ['ATTEMPT-CURRENT'],
      ['ATTEMPT-OLD'],
    ]);
    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'PT-OLD',
    });
    expect(wrapper.text()).toContain('current transfer request');
    expect(wrapper.text()).toContain('old transfer response');
    expect(wrapper.text()).toContain('old callback payload');
  });

  it('submits Transfer initiation directly from one Drawer', async () => {
    runtime.drawerData = withdrawal();
    runtime.api.getWithdrawalTransferChannels.mockResolvedValueOnce([
      {
        id: 'CHANNEL-1',
        provider: 'nekpay',
        providerChannelCode: '520',
        title: 'NekPay',
      },
    ]);
    const wrapper = mountDrawer(TransferInitiation);
    await drawerOptions().onOpenChange(true);
    await flushPromises();
    expect(wrapper.findAll('[data-test="option-group"]')).toHaveLength(0);
    await wrapper.find('[data-test="select-channel"]').trigger('click');
    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.initiateWithdrawalTransfer).toHaveBeenCalledWith(
      'WITH-1',
      'CHANNEL-1',
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('protects a selected Transfer channel on close', async () => {
    runtime.drawerData = withdrawal();
    runtime.api.getWithdrawalTransferChannels.mockResolvedValueOnce([]);
    const wrapper = mountDrawer(TransferInitiation);
    const options = drawerOptions();
    await options.onOpenChange(true);
    await wrapper.find('[data-test="select-channel"]').trigger('click');

    await options.onBeforeClose();
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);
  });

  it('submits recipient changes directly from one Drawer', async () => {
    runtime.drawerData = withdrawal();
    const wrapper = mountDrawer(Recipient);
    await drawerOptions().onOpenChange(true);
    runtime.formValues.reason = 'Bank details verified';

    expect(runtime.formValues.paymentBankId).toBe('BANK-1');

    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalRecipient).toHaveBeenCalledWith(
      'WITH-1',
      {
        accountHolder: 'Ada Customer',
        accountNumber: '0123456789',
        paymentBankId: 'BANK-1',
        reason: 'Bank details verified',
      },
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('protects recipient edits on close', async () => {
    runtime.drawerData = withdrawal();
    mountDrawer(Recipient);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.reason = 'Bank details verified';

    await options.onBeforeClose();
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);
  });

  it('queries evidence independently and submits an optional confirmation reason', async () => {
    const submit = vi.fn().mockResolvedValue(undefined);
    runtime.drawerData = {
      withdrawal: withdrawal(),
      title: 'Confirm success',
      impact: 'Impact',
      submit,
    };
    const result = {
      providerTransactionNo: 'PROVIDER-1',
      queriedAt: '2026-08-20T01:02:03Z',
      status: 'SUCCEEDED',
      transferAmount: '100.00',
    } satisfies WithdrawalApi.TransferOrderQueryResult;
    runtime.api.queryAdminWithdrawalTransferOrder.mockResolvedValue(result);
    const wrapper = mountDrawer(TransferReconciliation);
    await drawerOptions().onOpenChange(true);
    await flushPromises();
    expect(
      runtime.api.queryAdminWithdrawalTransferOrder,
    ).not.toHaveBeenCalled();
    await button(wrapper, 'page.finance.withdrawal.queryTransferOrder').trigger(
      'click',
    );
    await flushPromises();
    expect(wrapper.text()).toContain(
      'page.finance.transferOrderStatuses.SUCCEEDED',
    );
    expect(submit).not.toHaveBeenCalled();
    await drawerOptions().onConfirm();
    expect(submit).toHaveBeenCalledWith(null);
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it.each(['Rejection reason', 'Termination reason'])(
    'requires %s and protects edits',
    async (reasonLabel) => {
      const submit = vi.fn().mockResolvedValue(undefined);
      runtime.drawerData = {
        withdrawal: withdrawal(),
        title: 'Confirm',
        impact: 'Impact',
        reasonLabel,
        submit,
      };
      const wrapper = mountDrawer(ReasonConfirmation);
      const options = drawerOptions();
      await options.onOpenChange(true);
      await options.onConfirm();
      expect(submit).not.toHaveBeenCalled();
      expect(wrapper.text()).toContain(
        'page.finance.withdrawal.reasonRequiredInvalid',
      );
      await wrapper.find('textarea').setValue('  Verified reason  ');
      await options.onBeforeClose();
      expect(runtime.confirmClose).toHaveBeenCalledWith(true);
      await options.onConfirm();
      expect(submit).toHaveBeenCalledWith('Verified reason');
    },
  );

  it('keeps failed confirmation input available and unlocks the Drawer', async () => {
    const error = new Error('Server rejected');
    runtime.drawerData = {
      withdrawal: withdrawal(),
      title: 'Confirm',
      impact: 'Impact',
      submit: vi.fn().mockRejectedValue(error),
    };
    const wrapper = mountDrawer(TransferReconciliation);
    await drawerOptions().onOpenChange(true);
    await wrapper.find('textarea').setValue('Verified');
    await expect(drawerOptions().onConfirm()).rejects.toBe(error);
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(wrapper.find('textarea').element.value).toBe('Verified');
  });

  it('keeps acknowledgement open on failure without collecting a reason', async () => {
    const error = new Error('Attempt state changed');
    runtime.api.confirmWithdrawalTransferAcknowledged.mockRejectedValueOnce(
      error,
    );
    runtime.drawerData = {
      withdrawal: withdrawal(),
    };
    const wrapper = mountDrawer(TransferAcknowledgement);
    await drawerOptions().onOpenChange(true);
    await flushPromises();
    expect(wrapper.find('textarea').exists()).toBe(false);
    expect(
      button(wrapper, 'page.finance.withdrawal.queryTransferOrder').exists(),
    ).toBe(true);
    await expect(drawerOptions().onConfirm()).rejects.toBe(error);
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toBeUndefined();
  });

  it('closes and requests a refresh after an uncertain retry', async () => {
    const error = new Error('Response lost');
    runtime.api.retryWithdrawalTransfer.mockRejectedValueOnce(error);
    runtime.drawerData = {
      withdrawal: withdrawal(),
    };
    const wrapper = mountDrawer(TransferRetry);
    await drawerOptions().onOpenChange(true);
    expect(wrapper.find('textarea').exists()).toBe(false);
    await expect(drawerOptions().onConfirm()).rejects.toBe(error);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('refresh')).toHaveLength(1);
    expect(wrapper.emitted('success')).toBeUndefined();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
  });

  it('loads an existing remark and permits clearing it', async () => {
    runtime.drawerData = {
      withdrawal: withdrawal({ remark: 'Existing' }),
    };
    const wrapper = mountDrawer(Remark);
    await drawerOptions().onOpenChange(true);
    expect(wrapper.find('textarea').element.value).toBe('Existing');
    await wrapper.find('textarea').setValue(' ');
    await drawerOptions().onConfirm();
    expect(runtime.api.updateWithdrawalRemark).toHaveBeenCalledWith(
      'WITH-1',
      null,
    );
  });

  it('keeps a failed remark edit available for retry', async () => {
    const error = new Error('Save failed');
    runtime.api.updateWithdrawalRemark.mockRejectedValueOnce(error);
    runtime.drawerData = {
      withdrawal: withdrawal({ remark: 'Existing' }),
    };
    const wrapper = mountDrawer(Remark);
    const options = drawerOptions();
    await options.onOpenChange(true);
    await wrapper.find('textarea').setValue('Updated');

    await expect(options.onConfirm()).rejects.toBe(error);
    expect(wrapper.find('textarea').element.value).toBe('Updated');
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toBeUndefined();
    await options.onBeforeClose();
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);

    await options.onConfirm();
    expect(runtime.api.updateWithdrawalRemark).toHaveBeenLastCalledWith(
      'WITH-1',
      'Updated',
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('permits recipient changes without a reason', async () => {
    runtime.drawerData = withdrawal();
    mountDrawer(Recipient);
    await drawerOptions().onOpenChange(true);
    await drawerOptions().onConfirm();
    expect(runtime.api.updateWithdrawalRecipient).toHaveBeenCalledWith(
      'WITH-1',
      {
        accountHolder: 'Ada Customer',
        accountNumber: '0123456789',
        paymentBankId: 'BANK-1',
        reason: null,
      },
    );
  });

  it('does not treat a failed initialization as unsaved recipient edits', async () => {
    runtime.drawerData = withdrawal();
    runtime.api.getPaymentBanks.mockRejectedValue(new Error('Unavailable'));
    mountDrawer(Recipient);
    await expect(drawerOptions().onOpenChange(true)).rejects.toThrow(
      'Unavailable',
    );
    expect(await drawerOptions().onBeforeClose()).toBe(true);
    await drawerOptions().onConfirm();
    expect(runtime.api.updateWithdrawalRecipient).not.toHaveBeenCalled();
  });

  it('discards query evidence when the target changes during a request', async () => {
    let resolve!: (value: WithdrawalApi.TransferOrderQueryResult) => void;
    runtime.api.queryAdminWithdrawalTransferOrder.mockReturnValue(
      new Promise((done) => {
        resolve = done;
      }),
    );
    const { mount } = await import('@vue/test-utils');
    const wrapper = mount(TransferOrderQuery, {
      props: { transactionNo: 'A' },
    });
    await button(wrapper, 'page.finance.withdrawal.queryTransferOrder').trigger(
      'click',
    );
    await wrapper.setProps({ transactionNo: 'B' });
    resolve({
      providerTransactionNo: 'OLD-EVIDENCE',
      queriedAt: '2026-08-20T00:00:00Z',
      status: 'SUCCEEDED',
      transferAmount: '100',
    });
    await flushPromises();
    expect(wrapper.text()).not.toContain('OLD-EVIDENCE');
    wrapper.unmount();
  });

  it('prevents an older detail response from replacing a newly opened Withdrawal', async () => {
    let resolveOld!: (value: WithdrawalApi.WithdrawalDetail) => void;
    runtime.api.getAdminWithdrawalDetail.mockReturnValueOnce(
      new Promise((resolve) => {
        resolveOld = resolve;
      }),
    );
    runtime.api.getAdminWithdrawalDetail.mockResolvedValueOnce({
      ...withdrawal({ id: 'B', accountHolder: 'Current recipient' }),
      transferAttempts: [],
    });
    const wrapper = mountDrawer(WithdrawalDetail);
    runtime.drawerData = { withdrawalId: 'A' };
    const oldRequest = drawerOptions().onOpenChange(true);
    await drawerOptions().onOpenChange(false);
    runtime.drawerData = { withdrawalId: 'B' };
    await drawerOptions().onOpenChange(true);
    resolveOld({
      ...withdrawal({ id: 'A', accountHolder: 'Stale recipient' }),
      transferAttempts: [],
    });
    await oldRequest;
    await flushPromises();
    expect(wrapper.text()).toContain('Current recipient');
    expect(wrapper.text()).not.toContain('Stale recipient');
  });

  it('ignores bank options loaded for a closed recipient session', async () => {
    let resolveOld!: (value: []) => void;
    runtime.api.getPaymentBanks.mockReturnValueOnce(
      new Promise((resolve) => {
        resolveOld = resolve;
      }),
    );
    runtime.drawerData = withdrawal({ id: 'A', accountHolder: 'Old' });
    mountDrawer(Recipient);
    const oldRequest = drawerOptions().onOpenChange(true);
    await flushPromises();
    await drawerOptions().onOpenChange(false);
    runtime.drawerData = withdrawal({ id: 'B', accountHolder: 'Current' });
    await drawerOptions().onOpenChange(true);
    resolveOld([]);
    await oldRequest;
    expect(runtime.formValues.accountHolder).toBe('Current');
    await drawerOptions().onConfirm();
    expect(runtime.api.updateWithdrawalRecipient).toHaveBeenCalledWith(
      'B',
      expect.objectContaining({ accountHolder: 'Current' }),
    );
  });

  it('enforces the remark code-point limit before requesting an update', async () => {
    runtime.drawerData = { withdrawal: withdrawal() };
    const wrapper = mountDrawer(Remark);
    await drawerOptions().onOpenChange(true);
    await wrapper.find('textarea').setValue('🚀'.repeat(501));
    await drawerOptions().onConfirm();
    expect(runtime.api.updateWithdrawalRemark).not.toHaveBeenCalled();
    await wrapper.find('textarea').setValue('🚀'.repeat(500));
    await drawerOptions().onConfirm();
    expect(runtime.api.updateWithdrawalRemark).toHaveBeenCalledWith(
      'WITH-1',
      '🚀'.repeat(500),
    );
  });

  it.each([ReasonConfirmation, TransferReconciliation])(
    'enforces the input code-point limit',
    async (component) => {
      const submit = vi.fn().mockResolvedValue(undefined);
      runtime.drawerData = {
        withdrawal: withdrawal(),
        title: 'Confirm',
        impact: 'Impact',
        reasonLabel: 'Reason',
        submit,
      };
      const wrapper = mountDrawer(component);
      await drawerOptions().onOpenChange(true);
      await wrapper.find('textarea').setValue('🚀'.repeat(501));
      await drawerOptions().onConfirm();
      expect(submit).not.toHaveBeenCalled();
      await wrapper.find('textarea').setValue('🚀'.repeat(500));
      await drawerOptions().onConfirm();
      expect(submit).toHaveBeenCalledWith('🚀'.repeat(500));
    },
  );
});
