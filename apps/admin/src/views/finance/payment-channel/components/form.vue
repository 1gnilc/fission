<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { PaymentChannelApi } from '#/api/finance';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { createPaymentChannel, updatePaymentChannel } from '#/api/finance';
import { $t } from '#/locales';

import {
  defaultPaymentProvider,
  paymentProviderOptions,
} from '../../payment-provider-options';

const emit = defineEmits<{ success: [] }>();

/** 支付渠道编辑草稿；可选查询地址在表单中用空字符串表示关闭。 */
type PaymentChannelForm = {
  /** SHPay 应用 ID 草稿；非 SHPay 或未填写时为空字符串，提交前按服务商转换。 */
  appId: string;
  /** 收款查单地址草稿；空白提交为 null，关闭该查询能力。 */
  collectionOrderQueryEndpoint: string;
  /** 收款查询独立密钥；首次启用地址时必填，已有查询配置时空白保留原值，清空地址时须空白。 */
  collectionOrderQuerySecret: string;
  /** 收款发起密钥；创建时必填，更新时省略或空白保留原值。 */
  collectionSecret: string;
  /** 待编辑渠道 ID；创建时省略。 */
  id?: string;
  /** 商户余额查询地址草稿；空白提交为 null，关闭该查询能力。 */
  mchBalanceQueryEndpoint: string;
  /** 商户余额查询独立密钥；首次启用地址时必填，已有查询配置时空白保留原值，清空地址时须空白。 */
  mchBalanceQuerySecret: string;
  /** 非 SHPay 的服务商渠道编码草稿；SHPay 或未填写时为空字符串，提交前按服务商转换。 */
  providerChannelCode: string;
  /** 转账查单地址草稿；空白提交为 null，关闭该查询能力。 */
  transferOrderQueryEndpoint: string;
  /** 转账查询独立密钥；首次启用地址时必填，已有查询配置时空白保留原值，清空地址时须空白。 */
  transferOrderQuerySecret: string;
  /** 转账发起密钥；创建时必填，更新时省略或空白保留原值。 */
  transferSecret: string;
} & Omit<
  PaymentChannelApi.PaymentChannelInput,
  | 'collectionOrderQueryEndpoint'
  | 'mchBalanceQueryEndpoint'
  | 'transferOrderQueryEndpoint'
>;

const DEFAULT_PAYMENT_CHANNEL_PRIORITY = 0;
const CONFIGURATION_MAX_LENGTH = 512;

const optionalEndpointRule = z
  .string()
  .refine((value) => [...value.trim()].length <= CONFIGURATION_MAX_LENGTH, {
    message: $t('finance.paymentChannel.configurationTooLong'),
  })
  .refine((value) => !value.trim() || isValidQueryEndpoint(value.trim()), {
    message: $t('finance.paymentChannel.endpointInvalid'),
  });

const requiredEndpointRule = optionalEndpointRule.refine(
  (value) => value.trim().length > 0,
  { message: $t('finance.paymentChannel.endpointInvalid') },
);

const optionalSecretRule = z
  .string()
  .refine(
    (value) =>
      !hasQuerySecret(value) || [...value].length <= CONFIGURATION_MAX_LENGTH,
    {
      message: $t('finance.paymentChannel.configurationTooLong'),
    },
  );

const requiredSecretRule = z
  .string()
  .refine(hasQuerySecret, {
    message: $t('finance.paymentChannel.secretRequired'),
  })
  .refine((value) => [...value].length <= CONFIGURATION_MAX_LENGTH, {
    message: $t('finance.paymentChannel.configurationTooLong'),
  });

const initialValues = ref<PaymentChannelForm>();
const saved = ref(false);

const schema: VbenFormSchema<PaymentChannelForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'title',
    label: $t('finance.paymentChannel.fields.title'),
    rules: 'required',
  },
  {
    component: 'InputNumber',
    componentProps: { min: 0, precision: 0 },
    defaultValue: DEFAULT_PAYMENT_CHANNEL_PRIORITY,
    fieldName: 'priority',
    label: $t('finance.paymentChannel.fields.priority'),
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
    label: $t('finance.paymentChannel.fields.provider'),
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
    label: $t('finance.paymentChannel.fields.appId'),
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
    label: $t('finance.paymentChannel.fields.providerChannelCode'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 191 },
    fieldName: 'mchId',
    label: $t('finance.paymentChannel.fields.mchId'),
    rules: 'required',
  },
  {
    component: 'Input',
    fieldName: 'collectionEndpoint',
    label: $t('finance.paymentChannel.fields.collectionEndpoint'),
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
    label: $t('finance.paymentChannel.fields.collectionSecret'),
  },
  {
    component: 'Input',
    fieldName: 'collectionOrderQueryEndpoint',
    label: $t('finance.paymentChannel.fields.collectionOrderQueryEndpoint'),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: {
      showPassword: true,
      type: 'password',
    },
    fieldName: 'collectionOrderQuerySecret',
    label: $t('finance.paymentChannel.fields.collectionOrderQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Input',
    fieldName: 'transferEndpoint',
    label: $t('finance.paymentChannel.fields.transferEndpoint'),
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
    label: $t('finance.paymentChannel.fields.transferSecret'),
  },
  {
    component: 'Input',
    fieldName: 'transferOrderQueryEndpoint',
    label: $t('finance.paymentChannel.fields.transferOrderQueryEndpoint'),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: {
      showPassword: true,
      type: 'password',
    },
    fieldName: 'transferOrderQuerySecret',
    label: $t('finance.paymentChannel.fields.transferOrderQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Input',
    fieldName: 'mchBalanceQueryEndpoint',
    label: $t('finance.paymentChannel.fields.mchBalanceQueryEndpoint'),
    rules: optionalEndpointRule,
  },
  {
    component: 'Input',
    componentProps: {
      showPassword: true,
      type: 'password',
    },
    fieldName: 'mchBalanceQuerySecret',
    label: $t('finance.paymentChannel.fields.mchBalanceQuerySecret'),
    rules: optionalSecretRule,
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'enabled',
    label: $t('finance.fields.status'),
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
    return confirmDiscardChanges(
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
    const mchBalanceQueryEndpoint = normalizeOptionalEndpoint(
      values.mchBalanceQueryEndpoint,
    );
    if (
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
      ElMessage.error($t('finance.paymentChannel.queryPairRequired'));
      return;
    }
    drawerApi.lock();
    try {
      const data: PaymentChannelApi.PaymentChannelInput = {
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
      // 密钥不做 trim 或大小写转换；未填写时省略以保留旧密钥，地址的规范化规则不能套用到密钥。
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
      ElMessage.success($t('finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    saved.value = false;
    const row = drawerApi.getData<Partial<PaymentChannelApi.PaymentChannel>>();
    const values: PaymentChannelForm = {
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
      title: row.id ? $t('finance.common.edit') : $t('finance.common.create'),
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

/** 新查询能力需要地址与密钥配对；已有地址允许省略密钥保留旧值，清空地址则不能同时提交新密钥。 */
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
