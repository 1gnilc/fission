<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import { Decimal } from '@vben/utils/decimal';
import { hasAtMostDecimalPlaces } from '@vben/utils/decimal-utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { createDepositAmountOption, updateDepositAmountOption } from '#/api';
import { $t } from '#/locales';
import { AMOUNT_INPUT_PATTERN } from '#/utils/amount';

const emit = defineEmits<{ success: [] }>();

interface DepositAmountForm {
  amount: string;
  gift: string;
  id?: string;
}

const initialValues = ref<DepositAmountForm>();
const saved = ref(false);

const schema: VbenFormSchema<DepositAmountForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      min: '0.01',
      step: '0.01',
      type: 'number',
    },
    defaultValue: '0.00',
    fieldName: 'amount',
    label: $t('page.finance.fields.amount'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) &&
          hasAtMostDecimalPlaces(new Decimal(value)) &&
          new Decimal(value).gt(0),
        {
          message: $t('page.finance.validation.positiveAmount'),
        },
      ),
  },
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      min: '0',
      step: '0.01',
      type: 'number',
    },
    defaultValue: '0.00',
    fieldName: 'gift',
    label: $t('page.finance.fields.gift'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) &&
          hasAtMostDecimalPlaces(new Decimal(value)),
        {
          message: $t('page.finance.validation.nonNegativeAmount'),
        },
      ),
  },
];

const [Form, formApi] = useVbenForm<DepositAmountForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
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
    const data: FinanceApi.DepositAmountOptionInput = {
      amount: values.amount,
      gift: values.gift,
    };
    drawerApi.lock();
    try {
      await (values.id
        ? updateDepositAmountOption(values.id, data)
        : createDepositAmountOption(data));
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
    const row = drawerApi.getData<Partial<FinanceApi.DepositAmountOption>>();
    const values: DepositAmountForm = {
      amount: row.amount ?? '0.00',
      gift: row.gift ?? '0.00',
      id: row.id,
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
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
