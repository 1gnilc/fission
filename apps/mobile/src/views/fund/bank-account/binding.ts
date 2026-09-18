import type { FinanceApi } from '#/api/core/finance';

import { reactive } from 'vue';

import { bindWithdrawalAccount } from '#/api/core';

/** 客户首次绑定提现银行账户的跨页面草稿，提交成功后清空。 */
interface WithdrawalAccountFormValues {
  /** 持卡人姓名草稿；提交时去除首尾空白并合并连续空白。 */
  accountHolder: string;
  /** 银行账号草稿；提交时去除所有空白并将英文字母转大写。 */
  accountNumber: string;
  /** 选中的启用银行对象；尚未选择时为 undefined。 */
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

/** 按账户协议规范化资料；支付密码不进入跨页面草稿，只有 API 明确成功后才清空资料。 */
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
