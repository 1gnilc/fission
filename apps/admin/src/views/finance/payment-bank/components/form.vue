<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { PaymentBankApi, PaymentProvider } from '#/api/finance';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm } from '#/adapter/form';
import {
  createPaymentBank,
  PaymentProviders,
  updatePaymentBank,
} from '#/api/finance';
import { $t } from '#/locales';

import { paymentProviderOptions } from '../../payment-provider-options';

const emit = defineEmits<{ success: [] }>();

/** 银行编辑表单中按服务商构造的路由编码字段名。 */
type ProviderBankCodeFieldName = `${PaymentProvider}BankCode`;

/** 银行编辑表单；各服务商路由代码以字符串保留前导零。 */
type PaymentBankForm = {
    /** 待编辑银行 ID；创建时省略。 */
    id?: string;
  } &
  Pick<
  PaymentBankApi.PaymentBankInput,
  'enabled' | 'name'
> & Record<ProviderBankCodeFieldName, string>;

const initialValues = ref<PaymentBankForm>();
const saved = ref(false);

const schema: VbenFormSchema<PaymentBankForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'name',
    label: $t('finance.fields.name'),
    rules: 'required',
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'enabled',
    label: $t('finance.fields.status'),
  },
  ...paymentProviderOptions.map(({ label, value }) => ({
    component: 'Input' as const,
    componentProps: { maxlength: 191 },
    fieldName: providerBankCodeFieldName(value),
    label: $t('finance.paymentBank.fields.providerBankCode', {
      paymentChannel: label,
    }),
  })),
];

const [Form, formApi] = useVbenForm<PaymentBankForm>({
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
    const providerBankCodes = PaymentProviders.flatMap((provider) => {
      const bankCode = values[providerBankCodeFieldName(provider)];
      return bankCode ? [{ bankCode, provider }] : [];
    });
    if (values.enabled && providerBankCodes.length === 0) {
      ElMessage.error(
        $t('finance.paymentBank.messages.providerBankCodeRequired'),
      );
      return;
    }
    const data: PaymentBankApi.PaymentBankInput = {
      enabled: values.enabled,
      name: values.name,
      providerBankCodes,
    };
    drawerApi.lock();
    try {
      await (values.id
        ? updatePaymentBank(values.id, data)
        : createPaymentBank(data));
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
    const row = drawerApi.getData<Partial<PaymentBankApi.PaymentBank>>();
    const values: PaymentBankForm = {
      enabled: row.enabled ?? true,
      id: row.id,
      name: row.name ?? '',
      nekpayBankCode: '',
      shpayBankCode: '',
      suppayBankCode: '',
      watchpayBankCode: '',
    };
    row.providerBankCodes?.forEach(({ bankCode, provider }) => {
      values[providerBankCodeFieldName(provider)] = bankCode;
    });
    drawerApi.setState({
      title: row.id ? $t('finance.common.edit') : $t('finance.common.create'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialValues.value = await formApi.getValues();
  },
});

function providerBankCodeFieldName(
  provider: PaymentProvider,
): ProviderBankCodeFieldName {
  return `${provider}BankCode`;
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
