<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { CustomerApi } from '#/api/customer';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm } from '#/adapter/form';
import { updateCustomerReferralTier } from '#/api/customer';
import { $t } from '#/locales';

import { useReferralTierOptions } from '../data';

const emit = defineEmits<{ success: [] }>();

interface ReferralTierForm {
  tier?: CustomerApi.ReferralTier;
}

interface ReferralTierPayload {
  customerId: string;
  tier?: CustomerApi.ReferralTier;
}

const initialValues = ref<ReferralTierForm>();
const saved = ref(false);

const schema: VbenFormSchema<ReferralTierForm>[] = [
  {
    component: 'Select',
    componentProps: { options: useReferralTierOptions() },
    fieldName: 'tier',
    label: $t('page.customer.form.referralTier'),
    rules: 'selectRequired',
  },
];

const [Form, formApi] = useVbenForm<ReferralTierForm>({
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
    if (!values.tier) return;
    const { customerId } = drawerApi.getData<ReferralTierPayload>();

    drawerApi.lock();
    try {
      await updateCustomerReferralTier(customerId, values.tier);
      saved.value = true;
      ElMessage.success($t('page.customer.messages.referralTierSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    saved.value = false;
    const payload = drawerApi.getData<ReferralTierPayload>();
    const values: ReferralTierForm = { tier: payload.tier };
    drawerApi.setState({ title: $t('page.customer.drawer.referralTierTitle') });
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
