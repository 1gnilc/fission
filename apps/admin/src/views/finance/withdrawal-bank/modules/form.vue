<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { useVbenForm } from '#/adapter/form';
import { createWithdrawalBank, updateWithdrawalBank } from '#/api';
import { $t } from '#/locales';

import { confirmDrawerClose } from '../../../system/components/dirty';

const emit = defineEmits<{ success: [] }>();

type WithdrawalBankForm = FinanceApi.WithdrawalBankInput & { id?: string };

const initialValues = ref<WithdrawalBankForm>();
const saved = ref(false);

const schema: VbenFormSchema<WithdrawalBankForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'name',
    label: $t('page.finance.fields.name'),
    rules: 'required',
  },
  {
    component: 'Input',
    componentProps: { maxlength: 191 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'code',
    label: $t('page.finance.fields.code'),
    rules: 'required',
  },
  {
    component: 'Switch',
    defaultValue: true,
    fieldName: 'status',
    label: $t('page.finance.fields.status'),
  },
];

const [Form, formApi] = useVbenForm<WithdrawalBankForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      !isEqual(await formApi.getValues(), initialValues.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues();
    const data: FinanceApi.WithdrawalBankInput = {
      code: values.code.trim(),
      name: normalizeDisplay(values.name),
      status: values.status,
    };
    drawerApi.lock();
    try {
      await (values.id
        ? updateWithdrawalBank(values.id, data)
        : createWithdrawalBank(data));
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
    const row = drawerApi.getData<Partial<FinanceApi.WithdrawalBank>>();
    const values: WithdrawalBankForm = {
      code: row.code ?? '',
      id: row.id,
      name: row.name ?? '',
      status: row.status ?? true,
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

function normalizeDisplay(value: string) {
  return value.trim().replaceAll(/\s+/gu, ' ');
}
</script>

<template>
  <Drawer class="w-full sm:max-w-lg">
    <Form />
  </Drawer>
</template>
