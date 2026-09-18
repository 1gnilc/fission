<script setup lang="ts">
import type { CustomerBalanceOperation } from '../data';

import type { VbenFormSchema } from '#/adapter/form';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import { Decimal, hasAtMostDecimalPlaces } from '@vben/utils/decimal';

import { ElDescriptions, ElDescriptionsItem, ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { addCustomerBalance, deductCustomerBalance } from '#/api/customer';
import { $t } from '#/locales';
import { AMOUNT_INPUT_PATTERN } from '#/utils/amount';

const emit = defineEmits<{ success: [] }>();

/** 客户奖励或处罚的金额输入表单。 */
interface BalanceForm {
  /** 待调整的正数金额，NGN 十进制字符串，最多两位有效小数；空字符串表示尚未填写。 */
  amount: string;
}

/** 打开客户余额调整抽屉时的客户和操作快照。 */
interface BalancePayload {
  /** 客户 ID，以十进制字符串传输。 */
  customerId: string;
  /** 确认操作时显示的客户名称。 */
  customerName: string;
  /** 本次余额操作方向：奖励增加或处罚扣减。 */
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
    label: $t('customer.form.balanceAmount'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) &&
          hasAtMostDecimalPlaces(value) &&
          new Decimal(value).gt(0),
        {
          message: $t('customer.validation.balanceAmount'),
        },
      ),
  },
];

const [Form, formApi] = useVbenForm<BalanceForm>({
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
    if (!valid || !payload.value) return;
    const values = await formApi.getValues();
    const current = payload.value;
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
            ? 'customer.messages.balanceAddSuccess'
            : 'customer.messages.balanceDeductSuccess',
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
          ? 'customer.drawer.balanceAddTitle'
          : 'customer.drawer.balanceDeductTitle',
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
    <ElDescriptions v-if="payload" :column="1" border>
      <ElDescriptionsItem label="ID">
        {{ payload.customerId }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('customer.detail.nickname')">
        {{ payload.customerName }}
      </ElDescriptionsItem>
    </ElDescriptions>
    <p class="customer-balance__warning">
      {{ $t('customer.messages.balanceAdjustmentWarning') }}
    </p>
    <Form />
  </Drawer>
</template>

<style scoped>
.customer-balance__warning {
  padding: 0.75rem;
  margin-bottom: 1rem;
  color: var(--el-color-warning-dark-2);
  background: var(--el-color-warning-light-9);
  border: 1px solid var(--el-color-warning-light-5);
}
</style>
