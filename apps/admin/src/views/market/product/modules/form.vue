<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { MarketApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import {
  createProduct,
  getImagePage,
  getProductCategoryList,
  updateProduct,
} from '#/api';
import { $t } from '#/locales';

import { confirmDrawerClose } from '../../../system/components/dirty';
import {
  isValidDailyEarningRate,
  isValidMarketName,
  isValidProductAmount,
} from '../../validation';

const emit = defineEmits<{ success: [] }>();
type ProductForm = MarketApi.ProductCreateInput & { id?: string };

const categoryOptions = ref<{ label: string; value: string }[]>([]);
const imageOptions = ref<{ label: string; value: string }[]>([]);
const initialValues = ref<ProductForm>();
const saved = ref(false);

const schema: VbenFormSchema<ProductForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Select',
    componentProps: () => ({ options: categoryOptions.value }),
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'categoryId',
    label: $t('page.marketProduct.form.category'),
    rules: 'selectRequired',
  },
  {
    component: 'InputNumber',
    componentProps: { max: 255, min: 1, precision: 0 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'level',
    label: $t('page.marketProduct.form.level'),
    rules: z.number().int().min(1).max(255),
  },
  {
    component: 'Input',
    fieldName: 'name',
    label: $t('page.marketProduct.form.name'),
    rules: z.string().refine(isValidMarketName, {
      message: $t('page.marketProduct.validation.name'),
    }),
  },
  {
    component: 'Select',
    componentProps: () => ({
      filterable: true,
      options: imageOptions.value,
    }),
    fieldName: 'image',
    formItemClass: 'col-span-full',
    label: $t('page.marketProduct.form.image'),
    rules: 'selectRequired',
  },
  {
    component: 'InputNumber',
    componentProps: { max: 3650, min: 1, precision: 0 },
    fieldName: 'periodDays',
    label: $t('page.marketProduct.form.periodDays'),
    rules: z.number().int().min(1).max(3650),
  },
  {
    component: 'Input',
    componentProps: { inputmode: 'decimal' },
    fieldName: 'amount',
    label: $t('page.marketProduct.form.amount'),
    rules: z.string().refine(isValidProductAmount, {
      message: $t('page.marketProduct.validation.amount'),
    }),
  },
  {
    component: 'Input',
    componentProps: { inputmode: 'decimal' },
    fieldName: 'dailyEarningRate',
    label: $t('page.marketProduct.form.dailyEarningRate'),
    rules: z.string().refine(isValidDailyEarningRate, {
      message: $t('page.marketProduct.validation.dailyEarningRate'),
    }),
  },
  {
    component: 'Switch',
    componentProps: { activeValue: 'ENABLED', inactiveValue: 'DISABLED' },
    defaultValue: 'ENABLED',
    fieldName: 'status',
    label: $t('page.marketProduct.form.status'),
  },
];

const [Form, formApi] = useVbenForm<ProductForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1 sm:grid-cols-2',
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
    const values = await formApi.getValues<ProductForm>();
    drawerApi.lock();
    try {
      await (values.id
        ? updateProduct({ ...values, id: values.id })
        : createProduct(values));
      saved.value = true;
      ElMessage.success($t('page.marketProduct.messages.saveSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    saved.value = false;
    const [categories, images] = await Promise.all([
      getProductCategoryList(),
      getImagePage({ currentPage: 1, pageSize: 200 }),
    ]);
    categoryOptions.value = categories.map((category) => ({
      label: `${category.name} (${category.code})`,
      value: category.id,
    }));
    imageOptions.value = images.list.map((image) => ({
      label: image.objectKey,
      value: image.objectKey,
    }));
    const row = drawerApi.getData<Partial<MarketApi.Product>>();
    const values: Partial<ProductForm> = {
      amount: row.amount ?? '',
      categoryId: row.categoryId ?? '',
      dailyEarningRate: row.dailyEarningRate ?? '',
      id: row.id,
      image: row.image ?? '',
      name: row.name ?? '',
      status: row.status ?? 'ENABLED',
    };
    if (row.level !== undefined) values.level = row.level;
    if (row.periodDays !== undefined) values.periodDays = row.periodDays;
    drawerApi.setState({
      title: row.id
        ? $t('page.marketProduct.drawer.editTitle')
        : $t('page.marketProduct.drawer.createTitle'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialValues.value = await formApi.getValues();
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <Form />
  </Drawer>
</template>
