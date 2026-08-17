<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { useVbenForm } from '#/adapter/form';
import { createPaymentChannel, updatePaymentChannel } from '#/api';
import { $t } from '#/locales';

import { confirmDrawerClose } from '../../../system/components/dirty';
import {
  defaultPaymentProvider,
  paymentProviderOptions,
} from '../../payment-provider-options';

const emit = defineEmits<{ success: [] }>();

type PaymentChannelForm = FinanceApi.PaymentChannelInput & {
  collectionSecret: string;
  id?: string;
  transferSecret: string;
};

const initialValues = ref<PaymentChannelForm>();
const saved = ref(false);

const schema: VbenFormSchema<PaymentChannelForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'title',
    label: $t('page.finance.paymentChannel.fields.title'),
    rules: 'required',
  },
  {
    component: 'Select',
    componentProps: {
      options: paymentProviderOptions,
    },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: {
          disabled: Boolean(values.id),
          options: paymentProviderOptions,
        },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'provider',
    label: $t('page.finance.paymentChannel.fields.provider'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 191 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'providerChannelCode',
    label: $t('page.finance.paymentChannel.fields.providerChannelCode'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 191 },
    fieldName: 'mchId',
    label: $t('page.finance.paymentChannel.fields.mchId'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 2048 },
    fieldName: 'collectionEndpoint',
    label: $t('page.finance.paymentChannel.fields.collectionEndpoint'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 4000, showPassword: true, type: 'password' },
    dependencies: {
      resolve: ({ values }) => ({ rules: values.id ? null : 'required' }),
      triggerFields: ['id'],
    },
    fieldName: 'collectionSecret',
    label: $t('page.finance.paymentChannel.fields.collectionSecret'),
  },
  {
    component: 'Input',
    componentProps: { maxlength: 2048 },
    fieldName: 'transferEndpoint',
    label: $t('page.finance.paymentChannel.fields.transferEndpoint'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 4000, showPassword: true, type: 'password' },
    dependencies: {
      resolve: ({ values }) => ({ rules: values.id ? null : 'required' }),
      triggerFields: ['id'],
    },
    fieldName: 'transferSecret',
    label: $t('page.finance.paymentChannel.fields.transferSecret'),
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'enabled',
    label: $t('page.finance.fields.status'),
  },
];

const [Form, formApi] = useVbenForm<PaymentChannelForm>({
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
      const data: FinanceApi.PaymentChannelInput = {
        collectionEndpoint: values.collectionEndpoint.trim(),
        enabled: values.enabled,
        mchId: values.mchId.trim(),
        provider: values.provider,
        providerChannelCode: values.providerChannelCode.trim(),
        title: normalizeDisplay(values.title),
        transferEndpoint: values.transferEndpoint.trim(),
      };
      if (values.collectionSecret) {
        data.collectionSecret = values.collectionSecret;
      }
      if (values.transferSecret) data.transferSecret = values.transferSecret;
      await (values.id
        ? updatePaymentChannel(values.id, data)
        : createPaymentChannel(data));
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
    const row = drawerApi.getData<Partial<FinanceApi.PaymentChannel>>();
    const values: PaymentChannelForm = {
      collectionEndpoint: row.collectionEndpoint ?? '',
      collectionSecret: '',
      enabled: row.enabled ?? true,
      id: row.id,
      mchId: row.mchId ?? '',
      provider: row.provider ?? defaultPaymentProvider,
      providerChannelCode: row.providerChannelCode ?? '',
      title: row.title ?? '',
      transferEndpoint: row.transferEndpoint ?? '',
      transferSecret: '',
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
