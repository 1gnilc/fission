import type { FinanceApi } from '#/api/core/finance';

import { reactive } from 'vue';

import { bindWithdrawalAccount } from '#/api/core';

interface WithdrawalAccountFormValues {
  accountHolder: string;
  accountNumber: string;
  paymentBank: FinanceApi.PaymentBank | undefined;
}

const formValues = reactive<WithdrawalAccountFormValues>({
  accountHolder: '',
  accountNumber: '',
  paymentBank: undefined,
});

function resetFormValues() {
  Object.assign(formValues, {
    accountHolder: '',
    accountNumber: '',
    paymentBank: undefined,
  });
}

async function submit(paymentPassword: string) {
  const bank = formValues.paymentBank;
  if (!bank) throw new Error('A Payment Bank must be selected before binding');

  await bindWithdrawalAccount({
    accountHolder: formValues.accountHolder.trim().replaceAll(/\s+/gu, ' '),
    accountNumber: formValues.accountNumber
      .replaceAll(/\s/gu, '')
      .replaceAll(/[a-z]/g, (value) => value.toUpperCase()),
    paymentBankId: bank.id,
    paymentPassword,
  });
  resetFormValues();
}

export const binding = {
  formValues,
  start: resetFormValues,
  submit,
};
