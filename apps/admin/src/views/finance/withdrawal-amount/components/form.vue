<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { WithdrawalAmountOptionApi } from '#/api/finance';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import {
  Decimal,
  hasAtMostDecimalPlaces,
  toPlainString,
} from '@vben/utils/decimal';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import {
  createWithdrawalAmountOption,
  updateWithdrawalAmountOption,
} from '#/api/finance';
import { $t } from '#/locales';
import { AMOUNT_INPUT_PATTERN } from '#/utils/amount';

const emit = defineEmits<{ success: [] }>();

/** 提现整 NGN 档位编辑草稿。 */
interface WithdrawalAmountForm {
  /** 提现档位金额，整 NGN 金额，以十进制字符串传输；空字符串表示尚未输入。 */
  amount: string;
  /** 待编辑档位 ID；创建时省略。 */
  id?: string;
}

const initialValues = ref<WithdrawalAmountForm>();
const saved = ref(false);

const schema: VbenFormSchema<WithdrawalAmountForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: {
      inputmode: 'numeric',
      min: '1',
      step: '1',
      type: 'number',
    },
    defaultValue: '0',
    fieldName: 'amount',
    label: $t('finance.fields.amount'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) &&
          hasAtMostDecimalPlaces(value, 0) &&
          new Decimal(value).gt(0),
        {
          message: $t('finance.validation.positiveIntegerAmount'),
        },
      ),
  },
];

const [Form, formApi] = useVbenForm<WithdrawalAmountForm>({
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
    const amount =
      AMOUNT_INPUT_PATTERN.test(values.amount) &&
      hasAtMostDecimalPlaces(values.amount, 0) &&
      new Decimal(values.amount).gt(0)
        ? toPlainString(new Decimal(values.amount), 0)
        : undefined;
    if (amount === undefined) return;
    drawerApi.lock();
    try {
      await (values.id
        ? updateWithdrawalAmountOption(values.id, amount)
        : createWithdrawalAmountOption(amount));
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
      drawerApi.getData<
        Partial<WithdrawalAmountOptionApi.WithdrawalAmountOption>
      >();
    const values: WithdrawalAmountForm = {
      amount: row.amount ?? '0',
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
