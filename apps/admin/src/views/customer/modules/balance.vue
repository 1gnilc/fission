<script setup lang="ts">
import type { CustomerBalanceOperation } from '../data';

import type { VbenFormSchema } from '#/adapter/form';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { FALLBACK_LOCALE } from '@vben/constants';
import { isEqual } from '@vben/utils';

import { ElMessage, ElMessageBox } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { addCustomerBalance, deductCustomerBalance } from '#/api';
import { $t } from '#/locales';
import { POSITIVE_AMOUNT_PATTERN } from '#/utils/amount';

import { confirmDrawerClose } from '../../system/components/dirty';

const emit = defineEmits<{ success: [] }>();

interface BalanceForm {
  amount: string;
}

interface BalancePayload {
  customerId: string;
  customerName: string;
  operation: CustomerBalanceOperation;
}

const INITIAL_BALANCE_AMOUNT = '0.00';

const initialValues = ref<BalanceForm>();
const payload = ref<BalancePayload>();
const saved = ref(false);

const schema: VbenFormSchema<BalanceForm>[] = [
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      min: '0.01',
      step: '0.01',
      type: 'number',
    },
    defaultValue: INITIAL_BALANCE_AMOUNT,
    fieldName: 'amount',
    label: $t('page.customer.form.balanceAmount'),
    rules: z.string().regex(POSITIVE_AMOUNT_PATTERN, {
      message: $t('page.customer.validation.balanceAmount'),
    }),
  },
];

const [Form, formApi] = useVbenForm<BalanceForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

function formatNgn(amount: string) {
  const [integerPart = '0', fractionPart = ''] = amount.split('.');
  const formatter = new Intl.NumberFormat(
    document.documentElement.lang || FALLBACK_LOCALE,
    {
      currency: 'NGN',
      currencyDisplay: 'code',
      maximumFractionDigits: 2,
      minimumFractionDigits: 2,
      style: 'currency',
    },
  );
  return formatter
    .formatToParts(BigInt(integerPart))
    .map((part) =>
      part.type === 'fraction' ? fractionPart.padEnd(2, '0') : part.value,
    )
    .join('');
}

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      !isEqual(await formApi.getValues(), initialValues.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid || !payload.value) return;
    const values = await formApi.getValues();
    const current = payload.value;
    try {
      await ElMessageBox.confirm(
        $t(
          current.operation === 'ADD'
            ? 'page.customer.messages.balanceAddConfirm'
            : 'page.customer.messages.balanceDeductConfirm',
          { amount: formatNgn(values.amount), name: current.customerName },
        ),
        $t(
          current.operation === 'ADD'
            ? 'page.customer.actions.addBalance'
            : 'page.customer.actions.deductBalance',
        ),
        { type: 'warning' },
      );
    } catch {
      return;
    }

    drawerApi.lock();
    try {
      await (current.operation === 'ADD'
        ? addCustomerBalance({
            amount: values.amount,
            customerId: current.customerId,
          })
        : deductCustomerBalance({
            amount: values.amount,
            customerId: current.customerId,
          }));
      saved.value = true;
      ElMessage.success(
        $t(
          current.operation === 'ADD'
            ? 'page.customer.messages.balanceAddSuccess'
            : 'page.customer.messages.balanceDeductSuccess',
        ),
      );
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) {
      payload.value = undefined;
      return;
    }
    saved.value = false;
    payload.value = drawerApi.getData<BalancePayload>();
    drawerApi.setState({
      title: $t(
        payload.value.operation === 'ADD'
          ? 'page.customer.drawer.balanceAddTitle'
          : 'page.customer.drawer.balanceDeductTitle',
      ),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues({ amount: INITIAL_BALANCE_AMOUNT }, false);
    initialValues.value = await formApi.getValues();
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
