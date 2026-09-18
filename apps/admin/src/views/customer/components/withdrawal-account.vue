<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import {
  getCustomerWithdrawalAccount,
  saveCustomerWithdrawalAccount,
} from '#/api/customer';
import { getPaymentBanks } from '#/api/finance';
import { $t } from '#/locales';

const emit = defineEmits<{ success: [] }>();

/** 管理员编辑客户已保存银行账户的表单。 */
interface WithdrawalAccountForm {
  /** 银行账户持有人姓名。 */
  accountHolder: string;
  /** 银行账号，使用字符串保留前导零；与银行 ID 共同构成账户身份。 */
  accountNumber: string;
  /** 所选支付银行 ID；尚未选择时省略，提交时必填。 */
  paymentBankId?: string;
}

const customerId = ref('');
const initialValues = ref<WithdrawalAccountForm>();

const schema: VbenFormSchema<WithdrawalAccountForm>[] = [
  {
    component: 'Select',
    componentProps: { clearable: true, filterable: true, options: [] },
    fieldName: 'paymentBankId',
    label: $t('customer.form.withdrawalBank'),
    rules: 'selectRequired',
  },
  {
    component: 'Input',
    fieldName: 'accountHolder',
    label: $t('customer.form.accountHolder'),
    rules: z
      .string()
      .refine(
        (value) =>
          value.length > 0 &&
          value.length <= 100 &&
          value === value.trim() &&
          !containsAsciiControlCharacter(value),
        { message: $t('customer.validation.accountHolder') },
      ),
  },
  {
    component: 'Input',
    fieldName: 'accountNumber',
    label: $t('customer.form.accountNumber'),
    rules: z
      .string()
      .regex(/^[\u0021-\u005A\u005B-\u0060\u007B-\u007E]{1,64}$/u, {
        message: $t('customer.validation.accountNumber'),
      }),
  },
];

const [Form, formApi] = useVbenForm<WithdrawalAccountForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    return confirmDiscardChanges(
      !isEqual(await formApi.getValues(), initialValues.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues();
    if (!values.paymentBankId) return;
    drawerApi.lock();
    try {
      const account = await saveCustomerWithdrawalAccount({
        accountHolder: values.accountHolder,
        accountNumber: values.accountNumber,
        customerId: customerId.value,
        paymentBankId: values.paymentBankId,
      });
      await formApi.setValues(
        {
          accountHolder: account.accountHolder,
          accountNumber: account.accountNumber,
          paymentBankId: account.paymentBankId,
        },
        false,
      );
      initialValues.value = await formApi.getValues();
      ElMessage.success($t('customer.messages.withdrawalAccountSuccess'));
      emit('success');
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    /** 打开客户操作抽屉时传入的目标身份。 */
    customerId.value = drawerApi.getData<{
      /** 本次操作或查看的客户 ID，以十进制字符串传输。 */
      customerId: string;
    }>().customerId;
    drawerApi.setState({
      loading: true,
      title: $t('customer.drawer.withdrawalAccountTitle'),
    });
    try {
      await formApi.updateSchema([
        {
          componentProps: { clearable: true, filterable: true, options: [] },
          fieldName: 'paymentBankId',
        },
      ]);
      await formApi.reset();
      await nextTick();
      await formApi.setValues(
        { accountHolder: '', accountNumber: '', paymentBankId: undefined },
        false,
      );
      initialValues.value = await formApi.getValues();
      const [account, banks] = await Promise.all([
        getCustomerWithdrawalAccount(customerId.value),
        getPaymentBanks(),
      ]);
      await formApi.updateSchema([
        {
          componentProps: {
            clearable: true,
            filterable: true,
            options: banks
              .filter((bank) => bank.enabled)
              .map((bank) => ({
                label: bank.name,
                value: bank.id,
              })),
          },
          fieldName: 'paymentBankId',
        },
      ]);
      const values: WithdrawalAccountForm = {
        accountHolder: account?.accountHolder ?? '',
        accountNumber: account?.accountNumber ?? '',
        paymentBankId: account?.paymentBankId,
      };
      await formApi.setValues(values, false);
      initialValues.value = await formApi.getValues();
    } finally {
      drawerApi.setState({ loading: false });
    }
  },
});

function containsAsciiControlCharacter(value: string) {
  return [...value].some((character) => {
    const codePoint = character.codePointAt(0);
    return codePoint !== undefined && (codePoint <= 31 || codePoint === 127);
  });
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
