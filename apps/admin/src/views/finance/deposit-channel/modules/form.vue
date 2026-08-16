<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { createDepositChannel, updateDepositChannel } from '#/api';
import { $t } from '#/locales';
import { POSITIVE_AMOUNT_PATTERN } from '#/utils/amount';

import { confirmDrawerClose } from '../../../system/components/dirty';

const emit = defineEmits<{ success: [] }>();

type DepositChannelForm = Omit<FinanceApi.DepositChannelInput, 'secret'> & {
  id?: string;
  secret: string;
};

const initialValues = ref<DepositChannelForm>();
const saved = ref(false);

const schema: VbenFormSchema<DepositChannelForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'title',
    label: $t('page.finance.depositChannel.fields.title'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'name',
    label: $t('page.finance.fields.name'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 2048 },
    fieldName: 'gateway',
    label: $t('page.finance.fields.gateway'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 128 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'code',
    label: $t('page.finance.depositChannel.fields.identifier'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 4000, rows: 4, type: 'textarea' },
    dependencies: {
      resolve: ({ values }) => ({ rules: values.id ? null : 'required' }),
      triggerFields: ['id'],
    },
    fieldName: 'secret',
    label: $t('page.finance.depositChannel.fields.secret'),
  },
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      min: '0.01',
      step: '0.01',
      type: 'number',
    },
    fieldName: 'minAmount',
    label: $t('page.finance.fields.minimum'),
    rules: z.string().regex(POSITIVE_AMOUNT_PATTERN, {
      message: $t('page.finance.validation.positiveAmount'),
    }),
  },
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      min: '0.01',
      step: '0.01',
      type: 'number',
    },
    fieldName: 'maxAmount',
    label: $t('page.finance.fields.maximum'),
    rules: z.string().regex(POSITIVE_AMOUNT_PATTERN, {
      message: $t('page.finance.validation.positiveAmount'),
    }),
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'status',
    label: $t('page.finance.fields.status'),
  },
];

const [Form, formApi] = useVbenForm<DepositChannelForm>({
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
    drawerApi.lock();
    try {
      const data: FinanceApi.DepositChannelInput = {
        code: values.code.trim(),
        gateway: values.gateway.trim(),
        maxAmount: values.maxAmount,
        minAmount: values.minAmount,
        name: normalizeDisplay(values.name),
        status: values.status,
        title: normalizeDisplay(values.title),
      };
      if (values.secret) data.secret = values.secret;
      await (values.id
        ? updateDepositChannel(values.id, data)
        : createDepositChannel(data));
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
    const row = drawerApi.getData<Partial<FinanceApi.DepositChannel>>();
    const values: DepositChannelForm = {
      code: row.code ?? '',
      gateway: row.gateway ?? '',
      id: row.id,
      maxAmount: row.maxAmount ?? '0.00',
      minAmount: row.minAmount ?? '0.00',
      name: row.name ?? '',
      secret: '',
      status: row.status ?? true,
      title: row.title ?? '',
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

function normalizeDisplay(value: string) {
  return value.trim().replaceAll(/\s+/gu, ' ');
}
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <Form />
  </Drawer>
</template>
