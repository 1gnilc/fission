<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import { CONTACT_PHONE_LENGTHS } from '@vben/utils/shared';

import { ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import {
  getCustomerWithdrawalAccount,
  getPaymentBanks,
  saveCustomerWithdrawalAccount,
} from '#/api';
import { $t } from '#/locales';
import { contactPhoneFields } from '#/utils/contact-phone-form';

import { confirmDrawerClose } from '../../system/components/dirty';

const emit = defineEmits<{ success: [] }>();

interface WithdrawalAccountForm {
  accountHolder: string;
  accountNumber: string;
  dialCode: string;
  phone: string;
  paymentBankId?: string;
}

const customerId = ref('');
const initialValues = ref<WithdrawalAccountForm>();

const schema: VbenFormSchema<WithdrawalAccountForm>[] = [
  ...contactPhoneFields<WithdrawalAccountForm>(),
  {
    component: 'Select',
    componentProps: { clearable: true, filterable: true, options: [] },
    fieldName: 'paymentBankId',
    label: $t('page.customer.form.withdrawalBank'),
    rules: 'selectRequired',
  },
  {
    component: 'Input',
    fieldName: 'accountHolder',
    label: $t('page.customer.form.accountHolder'),
    rules: z
      .string()
      .refine(
        (value) =>
          value.length > 0 &&
          value.length <= 100 &&
          value === value.trim() &&
          !containsAsciiControlCharacter(value),
        { message: $t('page.customer.validation.accountHolder') },
      ),
  },
  {
    component: 'Input',
    fieldName: 'accountNumber',
    label: $t('page.customer.form.accountNumber'),
    rules: z
      .string()
      .regex(/^[\u0021-\u005A\u005B-\u0060\u007B-\u007E]{1,64}$/u, {
        message: $t('page.customer.validation.accountNumber'),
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
    return confirmDrawerClose(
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
        dialCode: values.dialCode,
        phone: values.phone,
        customerId: customerId.value,
        paymentBankId: values.paymentBankId,
      });
      await formApi.setValues(
        {
          accountHolder: account.accountHolder,
          accountNumber: account.accountNumber,
          dialCode: account.dialCode,
          phone: account.phone,
          paymentBankId: account.paymentBankId,
        },
        false,
      );
      initialValues.value = await formApi.getValues();
      ElMessage.success($t('page.customer.messages.withdrawalAccountSuccess'));
      emit('success');
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    customerId.value = String(
      drawerApi.getData<{ customerId: string }>().customerId,
    );
    drawerApi.setState({
      loading: true,
      title: $t('page.customer.drawer.withdrawalAccountTitle'),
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
        {
          accountHolder: '',
          accountNumber: '',
          dialCode: Object.keys(CONTACT_PHONE_LENGTHS)[0] ?? '',
          phone: '',
          paymentBankId: undefined,
        },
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
              .filter(
                (bank) => bank.enabled && bank.providerBankCodes.length > 0,
              )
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
        dialCode:
          account?.dialCode ?? Object.keys(CONTACT_PHONE_LENGTHS)[0] ?? '',
        phone: account?.phone ?? '',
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
