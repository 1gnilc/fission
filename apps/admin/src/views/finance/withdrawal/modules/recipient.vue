<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import { CONTACT_PHONE_LENGTHS } from '@vben/utils/shared';

import { ElAlert, ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { getPaymentBanks, updateWithdrawalRecipient } from '#/api';
import { $t } from '#/locales';
import { contactPhoneFields } from '#/utils/contact-phone-form';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import {
  isValidRecipientDisplayName,
  isValidRecipientProtocolValue,
} from '../validation';

interface RecipientForm {
  accountHolder: string;
  accountNumber: string;
  dialCode: string;
  phone: string;
  paymentBankId?: string;
  reason: string;
}

const emit = defineEmits<{ success: [] }>();

const withdrawalId = ref('');
const initialForm = ref<RecipientForm>();
const saved = ref(false);

const schema: VbenFormSchema<RecipientForm>[] = [
  ...contactPhoneFields<RecipientForm>(),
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
    label: $t('page.finance.withdrawal.accountHolder'),
    rules: z
      .string()
      .refine((value) => isValidRecipientDisplayName(value, 100), {
        message: $t('page.finance.withdrawal.recipientInvalid'),
      }),
  },
  {
    component: 'Input',
    fieldName: 'accountNumber',
    label: $t('page.finance.withdrawal.accountNumber'),
    rules: z
      .string()
      .refine((value) => isValidRecipientProtocolValue(value, 191), {
        message: $t('page.finance.withdrawal.recipientInvalid'),
      }),
  },
  {
    component: 'Input',
    componentProps: { type: 'textarea' },
    fieldName: 'reason',
    label: $t('page.finance.withdrawal.recipientChangeReason'),
    rules: z
      .string()
      .refine((value) => isValidRecipientProtocolValue(value, 500), {
        message: $t('page.finance.withdrawal.recipientReasonInvalid'),
      }),
  },
];

const [Form, formApi] = useVbenForm<RecipientForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  confirmText: $t('page.rbacCommon.save'),
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      !isEqual(await formApi.getValues(), initialForm.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid || !withdrawalId.value) return;
    const values = await formApi.getValues();
    if (!values.paymentBankId) return;
    drawerApi.lock();
    try {
      await updateWithdrawalRecipient(withdrawalId.value, {
        accountHolder: values.accountHolder,
        accountNumber: values.accountNumber,
        dialCode: values.dialCode,
        phone: values.phone,
        paymentBankId: values.paymentBankId,
        reason: values.reason,
      });
      saved.value = true;
      ElMessage.success($t('page.finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    const withdrawal = drawerApi.getData<FinanceApi.Withdrawal>();
    const values: RecipientForm = {
      accountHolder: withdrawal.accountHolder,
      accountNumber: withdrawal.accountNumber,
      dialCode:
        withdrawal.recipientDialCode ??
        Object.keys(CONTACT_PHONE_LENGTHS)[0] ??
        '',
      phone: withdrawal.recipientPhone ?? '',
      paymentBankId: withdrawal.paymentBankId,
      reason: '',
    };
    withdrawalId.value = withdrawal.id;
    saved.value = false;
    drawerApi.setState({ title: $t('page.finance.withdrawal.editRecipient') });
    drawerApi.setState({ loading: true });
    try {
      await formApi.updateSchema([
        {
          componentProps: { clearable: true, filterable: true, options: [] },
          fieldName: 'paymentBankId',
        },
      ]);
      await formApi.reset();
      await nextTick();
      const banks = await getPaymentBanks();
      await formApi.updateSchema([
        {
          componentProps: {
            clearable: true,
            filterable: true,
            options: banks
              .filter(
                (bank) => bank.enabled && bank.providerBankCodes.length > 0,
              )
              .map((bank) => ({ label: bank.name, value: bank.id })),
          },
          fieldName: 'paymentBankId',
        },
      ]);
      await formApi.setValues(values, false);
      initialForm.value = await formApi.getValues();
    } finally {
      drawerApi.setState({ loading: false });
    }
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-xl">
    <ElAlert
      :title="
        $t('page.finance.withdrawal.recipientChangeImpact', {
          id: withdrawalId,
        })
      "
      class="finance-record-alert withdrawal-recipient__warning"
      show-icon
      type="warning"
    />
    <Form />
  </Drawer>
</template>

<style scoped>
.withdrawal-recipient__warning {
  margin-bottom: 1rem;
}
</style>
