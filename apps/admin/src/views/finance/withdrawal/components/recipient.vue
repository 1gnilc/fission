<script setup lang="ts">
import type { RecipientData } from '../drawer-contracts';

import type { VbenFormSchema } from '#/adapter/form';

import { nextTick, onBeforeUnmount, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElAlert, ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { getPaymentBanks, updateWithdrawalRecipient } from '#/api/finance';
import { $t } from '#/locales';

import {
  isValidRecipientDisplayName,
  isValidRecipientProtocolValue,
} from '../recipient-validation';

/** 管理员替换单笔提现收款人快照的草稿。 */
interface RecipientForm {
  /** 银行账户持有人姓名。 */
  accountHolder: string;
  /** 银行账号，使用字符串保留前导零；与银行 ID 共同构成账户身份。 */
  accountNumber: string;
  /** 所选支付银行 ID；未选择时省略，提交时必填。 */
  paymentBankId?: string;
  /** 可选的收款人修改说明；空白提交为 null。 */
  reason: string;
}

const emit = defineEmits<{ success: [] }>();

const withdrawalId = ref('');
const initialForm = ref<RecipientForm>();
const saved = ref(false);
const initialized = ref(false);
let loadGeneration = 0;
onBeforeUnmount(() => {
  loadGeneration++;
});

const schema: VbenFormSchema<RecipientForm>[] = [
  {
    component: 'Select',
    componentProps: { clearable: true, filterable: true, options: [] },
    fieldName: 'paymentBankId',
    label: $t('finance.withdrawal.recipientBank'),
    rules: 'selectRequired',
  },
  {
    component: 'Input',
    fieldName: 'accountHolder',
    label: $t('finance.withdrawal.accountHolder'),
    rules: z
      .string()
      .refine((value) => isValidRecipientDisplayName(value, 100), {
        message: $t('finance.withdrawal.recipientInvalid'),
      }),
  },
  {
    component: 'Input',
    fieldName: 'accountNumber',
    label: $t('finance.withdrawal.accountNumber'),
    rules: z
      .string()
      .refine((value) => isValidRecipientProtocolValue(value, 191), {
        message: $t('finance.withdrawal.recipientInvalid'),
      }),
  },
  {
    component: 'Input',
    componentProps: { type: 'textarea' },
    fieldName: 'reason',
    label: $t('finance.withdrawal.recipientChangeReason'),
    rules: z
      .string()
      .refine(
        (value) => !value.trim() || isValidRecipientProtocolValue(value, 500),
        {
          message: $t('finance.withdrawal.recipientReasonInvalid'),
        },
      ),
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
  confirmText: $t('rbacCommon.save'),
  async onBeforeClose() {
    if (saved.value || !initialized.value) return true;
    return confirmDiscardChanges(
      !isEqual(await formApi.getValues(), initialForm.value),
    );
  },
  async onConfirm() {
    if (!initialized.value) return;
    const id = withdrawalId.value;
    const generation = loadGeneration;
    const { valid } = await formApi.validate();
    if (!valid || generation !== loadGeneration) return;
    const values = await formApi.getValues();
    if (!values.paymentBankId || generation !== loadGeneration) return;
    drawerApi.lock();
    try {
      await updateWithdrawalRecipient(id, {
        accountHolder: values.accountHolder,
        accountNumber: values.accountNumber,
        paymentBankId: values.paymentBankId,
        reason: values.reason.trim() ? values.reason : null,
      });
      saved.value = true;
      ElMessage.success($t('finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    const generation = ++loadGeneration;
    initialized.value = false;
    initialForm.value = undefined;
    if (!open) {
      withdrawalId.value = '';
      return;
    }
    const withdrawal = drawerApi.getData<RecipientData>();
    const values: RecipientForm = {
      accountHolder: withdrawal.accountHolder,
      accountNumber: withdrawal.accountNumber,
      paymentBankId: withdrawal.paymentBankId,
      reason: '',
    };
    withdrawalId.value = withdrawal.id;
    saved.value = false;
    drawerApi.setState({ title: $t('finance.withdrawal.editRecipient') });
    drawerApi.setState({ loading: true });
    try {
      await formApi.updateSchema([
        {
          componentProps: { clearable: true, filterable: true, options: [] },
          fieldName: 'paymentBankId',
        },
      ]);
      if (generation !== loadGeneration) return;
      await formApi.reset();
      await nextTick();
      if (generation !== loadGeneration) return;
      const banks = await getPaymentBanks();
      if (generation !== loadGeneration) return;
      await formApi.updateSchema([
        {
          componentProps: {
            clearable: true,
            filterable: true,
            options: banks
              .filter((bank) => bank.enabled)
              .map((bank) => ({ label: bank.name, value: bank.id })),
          },
          fieldName: 'paymentBankId',
        },
      ]);
      if (generation !== loadGeneration) return;
      await formApi.setValues(values, false);
      if (generation !== loadGeneration) return;
      const baseline = await formApi.getValues();
      if (generation !== loadGeneration) return;
      initialForm.value = baseline;
      initialized.value = true;
    } finally {
      if (generation === loadGeneration) drawerApi.setState({ loading: false });
    }
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-xl">
    <ElAlert
      :title="
        $t('finance.withdrawal.recipientChangeImpact', {
          id: withdrawalId,
        })
      "
      class="withdrawal-recipient__warning"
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
