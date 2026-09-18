<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { DepositAmountOptionApi } from '#/api/finance';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import { Decimal, hasAtMostDecimalPlaces } from '@vben/utils/decimal';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import {
  createDepositAmountOption,
  updateDepositAmountOption,
} from '#/api/finance';
import { $t } from '#/locales';
import { AMOUNT_INPUT_PATTERN } from '#/utils/amount';

const emit = defineEmits<{ success: [] }>();

/** 充值金额与赠金档位编辑草稿。 */
interface DepositAmountForm {
  /** 充值目标金额，NGN 十进制字符串，最多两位有效小数；空字符串表示尚未输入。 */
  amount: string;
  /** 该档位可获得的赠金，NGN 十进制字符串，最多两位有效小数；空字符串表示尚未输入。 */
  gift: string;
  /** 待编辑档位 ID；创建时省略。 */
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
    label: $t('finance.fields.amount'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) &&
          hasAtMostDecimalPlaces(value) &&
          new Decimal(value).gt(0),
        {
          message: $t('finance.validation.positiveAmount'),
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
    label: $t('finance.fields.gift'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) && hasAtMostDecimalPlaces(value),
        {
          message: $t('finance.validation.nonNegativeAmount'),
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
    const data: DepositAmountOptionApi.DepositAmountOptionInput = {
      amount: values.amount,
      gift: values.gift,
    };
    drawerApi.lock();
    try {
      await (values.id
        ? updateDepositAmountOption(values.id, data)
        : createDepositAmountOption(data));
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
    const row =
      drawerApi.getData<Partial<DepositAmountOptionApi.DepositAmountOption>>();
    const values: DepositAmountForm = {
      amount: row.amount ?? '0.00',
      gift: row.gift ?? '0.00',
      id: row.id,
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
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
