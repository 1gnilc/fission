<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { MarketApi } from '#/api/market';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { createProductCategory, updateProductCategory } from '#/api/market';
import { $t } from '#/locales';

import { isValidCategoryCode, isValidMarketName } from '../../validation';

const emit = defineEmits<{ success: [] }>();
type ProductCategoryForm = MarketApi.ProductCategoryCreateInput & {
  id?: string;
};

const initialValues = ref<ProductCategoryForm>();
const saved = ref(false);

const schema: VbenFormSchema<ProductCategoryForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    fieldName: 'name',
    label: $t('page.marketCategory.form.name'),
    rules: z.string().refine(isValidMarketName, {
      message: $t('page.marketCategory.validation.name'),
    }),
  },
  {
    component: 'Input',
    componentProps: { maxlength: 64 },
    fieldName: 'code',
    label: $t('page.marketCategory.form.code'),
    rules: z.string().refine(isValidCategoryCode, {
      message: $t('page.marketCategory.validation.code'),
    }),
  },
];

const [Form, formApi] = useVbenForm<ProductCategoryForm>({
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
    const values = await formApi.getValues<ProductCategoryForm>();
    drawerApi.lock();
    try {
      await (values.id
        ? updateProductCategory({ ...values, id: values.id })
        : createProductCategory(values));
      saved.value = true;
      ElMessage.success($t('page.marketCategory.messages.saveSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    saved.value = false;
    const row = drawerApi.getData<Partial<MarketApi.ProductCategory>>();
    const values: ProductCategoryForm = {
      code: row.code ?? '',
      id: row.id,
      name: row.name ?? '',
    };
    drawerApi.setState({
      title: row.id
        ? $t('page.marketCategory.drawer.editTitle')
        : $t('page.marketCategory.drawer.createTitle'),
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
