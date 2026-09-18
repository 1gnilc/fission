<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { createPaymentChannel, updatePaymentChannel } from '#/api';
import { $t } from '#/locales';

import { confirmDrawerClose } from '../../../system/components/dirty';
import {
  defaultPaymentProvider,
  paymentProviderOptions,
} from '../../payment-provider-options';

const emit = defineEmits<{ success: [] }>();

type PaymentChannelForm = Omit<
  FinanceApi.PaymentChannelInput,
  | 'bankListQueryEndpoint'
  | 'collectionOrderQueryEndpoint'
  | 'mchBalanceQueryEndpoint'
  | 'transferOrderQueryEndpoint'
> & {
  appId: string;
  bankListQueryEndpoint: string;
  bankListQuerySecret: string;
  collectionOrderQueryEndpoint: string;
  collectionOrderQuerySecret: string;
  collectionSecret: string;
  id?: string;
  mchBalanceQueryEndpoint: string;
  mchBalanceQuerySecret: string;
  providerChannelCode: string;
  transferOrderQueryEndpoint: string;
  transferOrderQuerySecret: string;
  transferSecret: string;
};

const DEFAULT_PAYMENT_CHANNEL_PRIORITY = 0;
const CONFIGURATION_MAX_LENGTH = 512;

const optionalEndpointRule = z
  .string()
  .refine((value) => [...value.trim()].length <= CONFIGURATION_MAX_LENGTH, {
    message: $t('page.finance.paymentChannel.configurationTooLong'),
  })
  .refine((value) => !value.trim() || isValidQueryEndpoint(value.trim()), {
    message: $t('page.finance.paymentChannel.endpointInvalid'),
  });

const requiredEndpointRule = optionalEndpointRule.refine(
  (value) => value.trim().length > 0,
  { message: $t('page.finance.paymentChannel.endpointInvalid') },
);

const optionalSecretRule = z
  .string()
  .refine(
    (value) =>
      !hasQuerySecret(value) || [...value].length <= CONFIGURATION_MAX_LENGTH,
    {
      message: $t('page.finance.paymentChannel.configurationTooLong'),
    },
  );

const requiredSecretRule = z
  .string()
  .refine(hasQuerySecret, {
    message: $t('page.finance.paymentChannel.secretRequired'),
  })
  .refine((value) => [...value].length <= CONFIGURATION_MAX_LENGTH, {
    message: $t('page.finance.paymentChannel.configurationTooLong'),
  });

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
    component: 'InputNumber',
    componentProps: { min: 0, precision: 0 },
    defaultValue: DEFAULT_PAYMENT_CHANNEL_PRIORITY,
    fieldName: 'priority',
    label: $t('page.finance.paymentChannel.fields.priority'),
    rules: 'selectRequired',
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
        if: values.provider === 'shpay',
      }),
      triggerFields: ['id', 'provider'],
    },
    fieldName: 'appId',
    label: $t('page.finance.paymentChannel.fields.appId'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 191 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
        if: values.provider !== 'shpay',
      }),
      triggerFields: ['id', 'provider'],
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
    fieldName: 'collectionEndpoint',
    label: $t('page.finance.paymentChannel.fields.collectionEndpoint'),
    rules: requiredEndpointRule,
  },
  {
    component: 'Input',
    componentProps: { showPassword: true, type: 'password' },
    dependencies: {
      resolve: ({ values }) => ({
        rules: values.id ? optionalSecretRule : requiredSecretRule,
      }),
      triggerFields: ['id'],
    },
    fieldName: 'collectionSecret',
    label: $t('page.finance.paymentChannel.fields.collectionSecret'),
  },
  {
    component: 'Input',
    fieldName: 'collectionOrderQueryEndpoint',
    label: $t(
      'page.finance.paymentChannel.fields.collectionOrderQueryEndpoint',
    ),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: {
      showPassword: true,
      type: 'password',
    },
    fieldName: 'collectionOrderQuerySecret',
    label: $t('page.finance.paymentChannel.fields.collectionOrderQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Input',
    fieldName: 'transferEndpoint',
    label: $t('page.finance.paymentChannel.fields.transferEndpoint'),
    rules: requiredEndpointRule,
  },
  {
    component: 'Input',
    componentProps: { showPassword: true, type: 'password' },
    dependencies: {
      resolve: ({ values }) => ({
        rules: values.id ? optionalSecretRule : requiredSecretRule,
      }),
      triggerFields: ['id'],
    },
    fieldName: 'transferSecret',
    label: $t('page.finance.paymentChannel.fields.transferSecret'),
  },
  {
    component: 'Input',
    fieldName: 'transferOrderQueryEndpoint',
    label: $t('page.finance.paymentChannel.fields.transferOrderQueryEndpoint'),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: {
      showPassword: true,
      type: 'password',
    },
    fieldName: 'transferOrderQuerySecret',
    label: $t('page.finance.paymentChannel.fields.transferOrderQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Input',
    fieldName: 'mchBalanceQueryEndpoint',
    label: $t('page.finance.paymentChannel.fields.mchBalanceQueryEndpoint'),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: {
      showPassword: true,
      type: 'password',
    },
    fieldName: 'mchBalanceQuerySecret',
    label: $t('page.finance.paymentChannel.fields.mchBalanceQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Input',
    fieldName: 'bankListQueryEndpoint',
    label: $t('page.finance.paymentChannel.fields.bankListQueryEndpoint'),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: { showPassword: true, type: 'password' },
    fieldName: 'bankListQuerySecret',
    label: $t('page.finance.paymentChannel.fields.bankListQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'enabled',
    label: $t('page.finance.fields.status'),
  },
];

const [Form, formApi] = useVbenForm<PaymentChannelForm>({
  commonConfig: {
    componentProps: { class: 'w-full' },
    labelWidth: 130,
  },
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
    const collectionOrderQueryEndpoint = normalizeOptionalEndpoint(
      values.collectionOrderQueryEndpoint,
    );
    const transferOrderQueryEndpoint = normalizeOptionalEndpoint(
      values.transferOrderQueryEndpoint,
    );
    const bankListQueryEndpoint = normalizeOptionalEndpoint(
      values.bankListQueryEndpoint,
    );
    const mchBalanceQueryEndpoint = normalizeOptionalEndpoint(
      values.mchBalanceQueryEndpoint,
    );
    if (
      !isValidQueryCapability(
        bankListQueryEndpoint,
        values.bankListQuerySecret,
        initialValues.value?.bankListQueryEndpoint,
      ) ||
      !isValidQueryCapability(
        collectionOrderQueryEndpoint,
        values.collectionOrderQuerySecret,
        initialValues.value?.collectionOrderQueryEndpoint,
      ) ||
      !isValidQueryCapability(
        transferOrderQueryEndpoint,
        values.transferOrderQuerySecret,
        initialValues.value?.transferOrderQueryEndpoint,
      ) ||
      !isValidQueryCapability(
        mchBalanceQueryEndpoint,
        values.mchBalanceQuerySecret,
        initialValues.value?.mchBalanceQueryEndpoint,
      )
    ) {
      ElMessage.error($t('page.finance.paymentChannel.queryPairRequired'));
      return;
    }
    drawerApi.lock();
    try {
      const data: FinanceApi.PaymentChannelInput = {
        bankListQueryEndpoint,
        collectionEndpoint: values.collectionEndpoint.trim(),
        collectionOrderQueryEndpoint,
        enabled: values.enabled,
        mchBalanceQueryEndpoint,
        mchId: values.mchId.trim(),
        priority: values.priority,
        provider: values.provider,
        title: normalizeDisplay(values.title),
        transferEndpoint: values.transferEndpoint.trim(),
        transferOrderQueryEndpoint,
      };
      if (values.provider === 'shpay') {
        data.appId = values.appId.trim();
      } else {
        data.providerChannelCode = values.providerChannelCode.trim();
      }
      if (hasQuerySecret(values.bankListQuerySecret)) {
        data.bankListQuerySecret = values.bankListQuerySecret;
      }
      if (values.collectionSecret) {
        data.collectionSecret = values.collectionSecret;
      }
      if (hasQuerySecret(values.collectionOrderQuerySecret)) {
        data.collectionOrderQuerySecret = values.collectionOrderQuerySecret;
      }
      if (hasQuerySecret(values.mchBalanceQuerySecret)) {
        data.mchBalanceQuerySecret = values.mchBalanceQuerySecret;
      }
      if (values.transferSecret) data.transferSecret = values.transferSecret;
      if (hasQuerySecret(values.transferOrderQuerySecret)) {
        data.transferOrderQuerySecret = values.transferOrderQuerySecret;
      }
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
      bankListQueryEndpoint: row.bankListQueryEndpoint ?? '',
      bankListQuerySecret: '',
      collectionEndpoint: row.collectionEndpoint ?? '',
      appId: row.appId ?? '',
      collectionOrderQueryEndpoint: row.collectionOrderQueryEndpoint ?? '',
      collectionOrderQuerySecret: '',
      collectionSecret: '',
      enabled: row.enabled ?? true,
      id: row.id,
      mchId: row.mchId ?? '',
      mchBalanceQueryEndpoint: row.mchBalanceQueryEndpoint ?? '',
      mchBalanceQuerySecret: '',
      priority: row.priority ?? DEFAULT_PAYMENT_CHANNEL_PRIORITY,
      provider: row.provider ?? defaultPaymentProvider,
      providerChannelCode: row.providerChannelCode ?? '',
      title: row.title ?? '',
      transferEndpoint: row.transferEndpoint ?? '',
      transferOrderQueryEndpoint: row.transferOrderQueryEndpoint ?? '',
      transferOrderQuerySecret: '',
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

function normalizeOptionalEndpoint(value: string) {
  return value.trim() || null;
}

function isValidQueryEndpoint(value: null | string) {
  if (!value) return true;
  try {
    const endpoint = new URL(value);
    return (
      endpoint.protocol === 'https:' &&
      Boolean(endpoint.hostname) &&
      !endpoint.username &&
      !endpoint.password
    );
  } catch {
    return false;
  }
}

function isValidQueryCapability(
  endpoint: null | string,
  secret: string,
  initialEndpoint?: string,
) {
  const hasSecret = hasQuerySecret(secret);
  if (!endpoint) return !hasSecret;
  return hasSecret || Boolean(initialEndpoint);
}

function hasQuerySecret(value: string) {
  return value.trim().length > 0;
}
</script>

<template>
  <Drawer class="w-full sm:max-w-4xl">
    <Form />
  </Drawer>
</template>
