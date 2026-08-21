<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { useVbenForm } from '#/adapter/form';
import { createPaymentBank, updatePaymentBank } from '#/api';
import { $t } from '#/locales';

import { confirmDrawerClose } from '../../../system/components/dirty';

const emit = defineEmits<{ success: [] }>();

type PaymentBankForm = Omit<FinanceApi.PaymentBankInput, 'channelTags'> & {
  channelTagsText: string;
  id?: string;
};

const initialValues = ref<PaymentBankForm>();
const saved = ref(false);

const schema: VbenFormSchema<PaymentBankForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'name',
    label: $t('page.finance.fields.name'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 191 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id), maxlength: 191 },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'bankCode',
    label: $t('page.finance.paymentBank.fields.bankCode'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: {
      placeholder: $t('page.finance.paymentBank.fields.channelTagsPlaceholder'),
    },
    fieldName: 'channelTagsText',
    label: $t('page.finance.paymentBank.fields.channelTags'),
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'enabled',
    label: $t('page.finance.fields.status'),
  },
];

const [Form, formApi] = useVbenForm<PaymentBankForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      !isEqual(await formApi.getValues(), initialValues.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues();
    const channelTags = parseChannelTags(values.channelTagsText);
    if (!channelTags) return;
    const data: FinanceApi.PaymentBankInput = {
      bankCode: values.bankCode,
      channelTags,
      enabled: values.enabled,
      name: normalizeDisplay(values.name),
    };
    drawerApi.lock();
    try {
      await (values.id
        ? updatePaymentBank(values.id, data)
        : createPaymentBank(data));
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
    saved.value = false;
    const row = drawerApi.getData<Partial<FinanceApi.PaymentBank>>();
    const values: PaymentBankForm = {
      bankCode: row.bankCode ?? '',
      channelTagsText: row.channelTags?.join(',') ?? '',
      enabled: row.enabled ?? true,
      id: row.id,
      name: row.name ?? '',
    };
    drawerApi.setState({
      title: row.id
        ? $t('page.finance.common.edit')
        : $t('page.finance.common.create'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialValues.value = await formApi.getValues();
  },
});

function parseChannelTags(value: string) {
  if (!value) return [];
  const values = value.split(',');
  if (values.some((item) => !/^[1-9]\d*$/u.test(item))) {
    ElMessage.error($t('page.finance.paymentBank.messages.channelTagsInvalid'));
    return undefined;
  }
  return [...new Set(values)].toSorted((left, right) => {
    const leftValue = BigInt(left);
    const rightValue = BigInt(right);
    if (leftValue === rightValue) return 0;
    return leftValue < rightValue ? -1 : 1;
  });
}

function normalizeDisplay(value: string) {
  return value.trim().replaceAll(/\s+/gu, ' ');
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
