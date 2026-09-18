<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { nextTick } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { replaceCustomerPassword } from '#/api/customer';
import { $t } from '#/locales';

import { isValidCustomerPassword } from '../validation';

const emit = defineEmits<{ success: [] }>();

/** 管理员替换指定客户登录密码的表单，不需要旧密码。 */
interface PasswordForm {
  /** 新密码的二次输入，仅用于界面一致性校验。 */
  confirmPassword: string;
  /** 新登录密码；提交时遵守客户密码规则。 */
  newPassword: string;
}

const passwordRule = z.string().refine(isValidCustomerPassword, {
  message: $t('customer.validation.password'),
});

const schema: VbenFormSchema<PasswordForm>[] = [
  {
    component: 'VbenInputPassword',
    componentProps: { passwordStrength: true },
    fieldName: 'newPassword',
    label: $t('customer.form.newPassword'),
    rules: passwordRule,
  },
  {
    component: 'VbenInputPassword',
    fieldName: 'confirmPassword',
    label: $t('customer.form.confirmPassword'),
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
      ElMessage.error($t('customer.validation.passwordMismatch'));
      return;
    }

    /** 打开客户操作抽屉时传入的目标身份。 */
    const customerId = drawerApi.getData<{
      /** 本次操作或查看的客户 ID，以十进制字符串传输。 */
      customerId: string;
    }>().customerId;
    drawerApi.lock();
    try {
      await replaceCustomerPassword(customerId, values.newPassword);
      ElMessage.success($t('customer.messages.passwordSuccess'));
      emit('success');
      await clearSecrets();
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    drawerApi.setState({ title: $t('customer.drawer.passwordTitle') });
    await formApi.reset();
    await nextTick();
    await clearSecrets();
  },
});

/** 每次重新打开、关闭或成功提交后清空密码字段，避免抽屉复用时回显上一客户的凭证。 */
async function clearSecrets() {
  await formApi.setValues({ confirmPassword: '', newPassword: '' }, false);
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
