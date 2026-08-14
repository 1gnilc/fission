<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { nextTick } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { replaceCustomerPassword } from '#/api';
import { $t } from '#/locales';

import { isValidCustomerPassword } from '../validation';

const emit = defineEmits<{ success: [] }>();

interface PasswordForm {
  confirmPassword: string;
  newPassword: string;
}

const passwordRule = z.string().refine(isValidCustomerPassword, {
  message: $t('page.customer.validation.password'),
});

const schema: VbenFormSchema<PasswordForm>[] = [
  {
    component: 'VbenInputPassword',
    componentProps: { passwordStrength: true },
    fieldName: 'newPassword',
    label: $t('page.customer.form.newPassword'),
    rules: passwordRule,
  },
  {
    component: 'VbenInputPassword',
    fieldName: 'confirmPassword',
    label: $t('page.customer.form.confirmPassword'),
    rules: 'required',
  },
];

const [Form, formApi] = useVbenForm<PasswordForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    await clearSecrets();
    return true;
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues<PasswordForm>();
    if (values.newPassword !== values.confirmPassword) {
      ElMessage.error($t('page.customer.validation.passwordMismatch'));
      await clearSecrets();
      return;
    }

    const customerId = String(
      drawerApi.getData<{ customerId: string }>().customerId,
    );
    drawerApi.lock();
    try {
      await replaceCustomerPassword(customerId, values.newPassword);
      ElMessage.success($t('page.customer.messages.passwordSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      await clearSecrets();
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    drawerApi.setState({ title: $t('page.customer.drawer.passwordTitle') });
    await formApi.reset();
    await nextTick();
    await clearSecrets();
  },
});

async function clearSecrets() {
  await formApi.setValues({ confirmPassword: '', newPassword: '' }, false);
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
