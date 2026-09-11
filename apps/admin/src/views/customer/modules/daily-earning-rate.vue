<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import { Decimal } from '@vben/utils/decimal';
import { hasAtMostDecimalPlaces } from '@vben/utils/decimal-utils';

import { ElAlert, ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { getCustomerInfo, updateCustomerDailyEarningRate } from '#/api';
import { $t } from '#/locales';

const emit = defineEmits<{ success: [] }>();

interface DailyEarningRateForm {
  dailyEarningRateOverride: string;
}

const initialValues = ref<DailyEarningRateForm>();
const customerId = ref('');
const loaded = ref(false);
const saved = ref(false);

const schema: VbenFormSchema<DailyEarningRateForm>[] = [
  {
    component: 'Input',
    componentProps: {
      clearable: true,
      inputmode: 'decimal',
      max: '100.00',
      min: '0.01',
      step: '0.01',
      type: 'number',
    },
    fieldName: 'dailyEarningRateOverride',
    label: $t('page.customer.form.dailyEarningRate'),
    rules: z.string().refine(validRate, {
      message: $t('page.customer.validation.dailyEarningRate'),
    }),
  },
];

const [Form, formApi] = useVbenForm<DailyEarningRateForm>({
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
    if (!loaded.value) return;
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues();
    drawerApi.lock();
    try {
      await updateCustomerDailyEarningRate(
        customerId.value,
        values.dailyEarningRateOverride || null,
      );
      saved.value = true;
      ElMessage.success($t('page.customer.messages.dailyEarningRateSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    loaded.value = false;
    saved.value = false;
    customerId.value = String(
      drawerApi.getData<{ customerId: string }>().customerId,
    );
    drawerApi.setState({
      loading: true,
      title: $t('page.customer.drawer.dailyEarningRateTitle'),
    });
    try {
      await formApi.reset();
      await nextTick();
      await formApi.setValues({ dailyEarningRateOverride: '' }, false);
      initialValues.value = await formApi.getValues();
      const customer = await getCustomerInfo(customerId.value);
      await formApi.setValues(
        {
          dailyEarningRateOverride: customer.dailyEarningRateOverride ?? '',
        },
        false,
      );
      initialValues.value = await formApi.getValues();
      loaded.value = true;
    } finally {
      drawerApi.setState({ loading: false });
    }
  },
});

function validRate(value: string) {
  if (value === '') return true;
  if (!/^(?:0|[1-9][0-9]{0,2})(?:\.[0-9]+)?$/u.test(value)) return false;
  const rate = new Decimal(value);
  return hasAtMostDecimalPlaces(rate) && rate.gte('0.01') && rate.lte('100');
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <ElAlert
      :closable="false"
      :title="$t('page.customer.form.dailyEarningRateHelp')"
      class="daily-earning-rate__help"
      show-icon
      type="info"
    />
    <Form />
  </Drawer>
</template>

<style scoped>
.daily-earning-rate__help {
  margin-bottom: 1rem;
}
</style>
