<script setup lang="ts">
import type { UploadFile, UploadFiles, UploadUserFile } from 'element-plus';

import type { VbenFormSchema } from '#/adapter/form';
import type { MarketApi } from '#/api';

import { h, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { createRequiredNumberRule, useVbenForm, z } from '#/adapter/form';
import { createProduct, getProductCategoryList, updateProduct } from '#/api';
import {
  IMAGE_TYPES,
  uploadImage,
  validateImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';

import { confirmDrawerClose } from '../../../system/components/dirty';
import { isValidMarketName } from '../../validation';

const emit = defineEmits<{ success: [] }>();

type ProductForm = MarketApi.ProductCreateInput & {
  files: UploadUserFile[];
  id?: string;
};

const MAX_PRODUCT_INTEGER = 2_147_483_647;

const categoryOptions = ref<{ label: string; value: string }[]>([]);
const initialValues = ref<Partial<ProductForm>>();
const saved = ref(false);

function onFileChange(file: UploadFile, files: UploadFiles) {
  if (!file.raw) return;
  try {
    validateImage(file.raw);
  } catch {
    if (file.url?.startsWith('blob:')) URL.revokeObjectURL(file.url);
    files.splice(0);
    void formApi.setFieldValue('files', [], false);
    ElMessage.error($t('page.marketProduct.validation.imageInvalid'));
  }
}

const schema: VbenFormSchema<ProductForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  { component: 'Input', fieldName: 'image', hide: true },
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
    componentProps: { controls: false, max: MAX_PRODUCT_INTEGER, min: 0 },
    description: $t('page.marketProduct.form.priorityHint'),
    fieldName: 'priority',
    label: $t('page.marketProduct.form.priority'),
    rules: createRequiredNumberRule({
      integer: true,
      max: MAX_PRODUCT_INTEGER,
      message: $t('page.marketProduct.validation.priority'),
      min: 0,
    }),
  },
  {
    component: 'InputNumber',
    componentProps: { controls: false, max: MAX_PRODUCT_INTEGER, min: 1 },
    description: $t('page.marketProduct.form.maxActiveOrdersHint'),
    fieldName: 'maxActiveOrders',
    label: $t('page.marketProduct.form.maxActiveOrders'),
    rules: createRequiredNumberRule({
      integer: true,
      max: MAX_PRODUCT_INTEGER,
      message: $t('page.marketProduct.validation.maxActiveOrders'),
      min: 1,
    }),
  },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'name',
    formItemClass: 'col-span-full',
    label: $t('page.marketProduct.form.name'),
    rules: z.string().refine(isValidMarketName, {
      message: $t('page.marketProduct.validation.name'),
    }),
  },
  {
    component: 'Upload',
    componentProps: {
      accept: IMAGE_TYPES.join(','),
      autoUpload: false,
      limit: 1,
      listType: 'picture-card',
      onChange: onFileChange,
      onExceed: () =>
        ElMessage.warning($t('page.marketProduct.validation.singleImage')),
    },
    defaultValue: [],
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: {
          class: values.files?.length ? 'product-form__upload--selected' : '',
        },
      }),
      triggerFields: ['files'],
    },
    description: $t('page.marketProduct.form.imageHint'),
    fieldName: 'files',
    formItemClass: 'col-span-full',
    label: $t('page.marketProduct.form.image'),
    renderComponentContent: () => ({
      default: () =>
        h(IconifyIcon, {
          'aria-label': $t('page.marketProduct.actions.selectImage'),
          class: 'size-6',
          icon: 'lucide:plus',
        }),
    }),
  },
  {
    component: 'InputNumber',
    componentProps: { controls: false, max: 3650, min: 1, precision: 0 },
    fieldName: 'periodDays',
    label: $t('page.marketProduct.form.periodDays'),
    rules: createRequiredNumberRule({
      integer: true,
      max: 3650,
      message: $t('page.marketProduct.validation.periodDays'),
      min: 1,
    }),
  },
  {
    component: 'InputNumber',
    componentProps: {
      controls: false,
      max: 9_999_999_999.99,
      min: 0.01,
      precision: 2,
    },
    fieldName: 'amount',
    label: $t('page.marketProduct.form.amount'),
    rules: createRequiredNumberRule({
      max: 9_999_999_999.99,
      message: $t('page.marketProduct.validation.amount'),
      min: 0.01,
    }),
  },
  {
    component: 'InputNumber',
    componentProps: { controls: false, max: 100, min: 0.01, precision: 2 },
    fieldName: 'dailyEarningRate',
    label: $t('page.marketProduct.form.dailyEarningRate'),
    rules: createRequiredNumberRule({
      max: 100,
      message: $t('page.marketProduct.validation.dailyEarningRate'),
      min: 0.01,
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
    const file = values.files[0]?.raw;
    if (!file && !values.image) {
      ElMessage.error($t('page.marketProduct.validation.imageRequired'));
      return;
    }

    drawerApi.lock();
    try {
      const uploaded = file ? await uploadImage(file) : undefined;
      const data: MarketApi.ProductCreateInput = {
        amount: values.amount,
        categoryId: values.categoryId,
        dailyEarningRate: values.dailyEarningRate,
        image: uploaded?.objectKey ?? values.image,
        maxActiveOrders: values.maxActiveOrders,
        name: values.name,
        periodDays: values.periodDays,
        priority: values.priority,
        status: values.status,
      };
      await (values.id
        ? updateProduct({ ...data, id: values.id })
        : createProduct(data));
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
    const categories = await getProductCategoryList();
    categoryOptions.value = categories.map((category) => ({
      label: `${category.name} (${category.code})`,
      value: category.id,
    }));
    const row = drawerApi.getData<Partial<MarketApi.Product>>();
    const values: Partial<ProductForm> = {
      amount: row.amount === undefined ? undefined : Number(row.amount),
      categoryId: row.categoryId ?? '',
      dailyEarningRate:
        row.dailyEarningRate === undefined
          ? undefined
          : Number(row.dailyEarningRate),
      files: row.imageUrl ? [{ name: row.image ?? '', url: row.imageUrl }] : [],
      id: row.id,
      image: row.image ?? '',
      maxActiveOrders: row.maxActiveOrders ?? 1,
      name: row.name ?? '',
      priority: row.priority ?? 0,
      status: row.status ?? 'ENABLED',
    };
    if (row.periodDays !== undefined) values.periodDays = row.periodDays;
    drawerApi.setState({
      title: row.id
        ? $t('page.marketProduct.drawer.editTitle')
        : $t('page.marketProduct.drawer.createTitle'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialValues.value = structuredClone(values);
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <Form />
  </Drawer>
</template>

<style scoped>
:deep(.product-form__upload--selected .el-upload--picture-card) {
  display: none;
}
</style>
