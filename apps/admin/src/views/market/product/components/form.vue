<script setup lang="ts">
import type { UploadFile, UploadFiles, UploadUserFile } from 'element-plus';

import type { VbenFormSchema } from '#/adapter/form';
import type { MarketApi } from '#/api/market';

import { h, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { isEqual } from '@vben/utils';
import { Decimal, hasAtMostDecimalPlaces } from '@vben/utils/decimal';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { createRequiredNumberRule, useVbenForm, z } from '#/adapter/form';
import {
  createProduct,
  getProductCategoryList,
  updateProduct,
} from '#/api/market';
import {
  IMAGE_TYPES,
  uploadImage,
  validateImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';

import { isValidMarketName } from '../../validation';

const emit = defineEmits<{ success: [] }>();

/** 收益产品创建或编辑表单；业务字段沿用创建输入，额外维护图片上传状态。 */
type ProductFormValues = {
  /** 产品图片的本地上传或展示列表。 */
  files: UploadUserFile[];
  /** 待编辑产品 ID；创建时省略。 */
  id?: string;
} & MarketApi.ProductCreateInput;

/** 收益产品编辑时可选择的产品分类。 */
const categoryOptions = ref<
  {
    /** 分类的显示名称。 */
    label: string;
    /** 分类 ID，以十进制字符串传输。 */
    value: string;
  }[]
>([]);
const initialValues = ref<Partial<ProductFormValues>>();
const saved = ref(false);
/** 当前表单已成功上传的图片快照，避免保存重试时重复上传同一文件。 */
let uploadedImage:
  | {
      /** 本地上传列表中的文件唯一标识，用于匹配当前所选文件。 */
      fileUid: number;
      /** 已成功上传并确认的受管图片对象键。 */
      objectKey: string;
    }
  | undefined;

function onFileChange(file: UploadFile, files: UploadFiles) {
  uploadedImage = undefined;
  if (!file.raw) return;
  try {
    validateImage(file.raw);
  } catch {
    if (file.url?.startsWith('blob:')) URL.revokeObjectURL(file.url);
    files.splice(0);
    void formApi.setFieldValue('files', [], false);
    ElMessage.error($t('marketProduct.validation.imageInvalid'));
  }
}

function validDecimal(value: string, maximum: string) {
  if (!/^(?:0|[1-9]\d*)(?:\.\d+)?$/u.test(value)) return false;
  const decimal = new Decimal(value);
  return (
    hasAtMostDecimalPlaces(decimal) &&
    decimal.gte('0.01') &&
    decimal.lte(maximum)
  );
}

const schema: VbenFormSchema<ProductFormValues>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  { component: 'Input', fieldName: 'imageObjectKey', hide: true },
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
    label: $t('marketProduct.form.category'),
    rules: 'selectRequired',
  },
  {
    component: 'InputNumber',
    componentProps: { controls: false, max: 255, min: 1, precision: 0 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: Boolean(values.id) },
      }),
      triggerFields: ['id'],
    },
    fieldName: 'level',
    label: $t('marketProduct.form.level'),
    rules: createRequiredNumberRule({
      integer: true,
      max: 255,
      message: $t('marketProduct.validation.level'),
      min: 1,
    }),
  },
  {
    component: 'Input',
    componentProps: { maxlength: 100 },
    fieldName: 'name',
    formItemClass: 'col-span-full',
    label: $t('marketProduct.form.name'),
    rules: z.string().refine(isValidMarketName, {
      message: $t('marketProduct.validation.name'),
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
      onRemove: () => {
        uploadedImage = undefined;
      },
      onExceed: () =>
        ElMessage.warning($t('marketProduct.validation.singleImage')),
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
    description: $t('marketProduct.form.imageHint'),
    fieldName: 'files',
    formItemClass: 'col-span-full',
    label: $t('marketProduct.form.image'),
    renderComponentContent: () => ({
      default: () =>
        h(IconifyIcon, {
          'aria-label': $t('marketProduct.actions.selectImage'),
          class: 'size-6',
          icon: 'lucide:plus',
        }),
    }),
  },
  {
    component: 'InputNumber',
    componentProps: { controls: false, max: 3650, min: 1, precision: 0 },
    fieldName: 'periodDays',
    label: $t('marketProduct.form.periodDays'),
    rules: createRequiredNumberRule({
      integer: true,
      max: 3650,
      message: $t('marketProduct.validation.periodDays'),
      min: 1,
    }),
  },
  {
    component: 'Input',
    componentProps: { inputmode: 'decimal' },
    fieldName: 'amount',
    label: $t('marketProduct.form.amount'),
    rules: z
      .string({ error: $t('marketProduct.validation.amount') })
      .refine((value) => validDecimal(value, '9999999999.99'), {
        message: $t('marketProduct.validation.amount'),
      }),
  },
  {
    component: 'Input',
    componentProps: { inputmode: 'decimal' },
    fieldName: 'dailyEarningRate',
    label: $t('marketProduct.form.dailyEarningRate'),
    rules: z
      .string({ error: $t('marketProduct.validation.dailyEarningRate') })
      .refine((value) => validDecimal(value, '100'), {
        message: $t('marketProduct.validation.dailyEarningRate'),
      }),
  },
  {
    component: 'Switch',
    componentProps: { activeValue: 'ENABLED', inactiveValue: 'DISABLED' },
    defaultValue: 'ENABLED',
    fieldName: 'status',
    label: $t('marketProduct.form.status'),
  },
];

const [Form, formApi] = useVbenForm<ProductFormValues>({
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
    const file = values.files[0]?.raw;
    if (!file && !values.imageObjectKey) {
      ElMessage.error($t('marketProduct.validation.imageRequired'));
      return;
    }

    drawerApi.lock();
    try {
      let imageObjectKey = values.imageObjectKey;
      if (file) {
        // 业务保存失败后的重试复用同一 File 已登记的对象键；重新选文件才重新上传。
        if (!uploadedImage || uploadedImage.fileUid !== file.uid) {
          const image = await uploadImage(file);
          uploadedImage = { fileUid: file.uid, objectKey: image.objectKey };
        }
        imageObjectKey = uploadedImage.objectKey;
      }
      const data: MarketApi.ProductCreateInput = {
        amount: values.amount,
        categoryId: values.categoryId,
        dailyEarningRate: values.dailyEarningRate,
        imageObjectKey,
        level: values.level,
        name: values.name,
        periodDays: values.periodDays,
        status: values.status,
      };
      await (values.id
        ? updateProduct({ ...data, id: values.id })
        : createProduct(data));
      saved.value = true;
      ElMessage.success($t('marketProduct.messages.saveSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    uploadedImage = undefined;
    if (!open) return;
    saved.value = false;
    const categories = await getProductCategoryList();
    categoryOptions.value = categories.map((category) => ({
      label: `${category.name} (${category.code})`,
      value: category.id,
    }));
    const row = drawerApi.getData<Partial<MarketApi.Product>>();
    const values: Partial<ProductFormValues> = {
      amount: row.amount,
      categoryId: row.categoryId ?? '',
      dailyEarningRate: row.dailyEarningRate,
      files: row.imageUrl
        ? [{ name: row.imageObjectKey ?? '', url: row.imageUrl }]
        : [],
      id: row.id,
      imageObjectKey: row.imageObjectKey ?? '',
      name: row.name ?? '',
      status: row.status ?? 'ENABLED',
    };
    if (row.level !== undefined) values.level = row.level;
    if (row.periodDays !== undefined) values.periodDays = row.periodDays;
    drawerApi.setState({
      title: row.id
        ? $t('marketProduct.drawer.editTitle')
        : $t('marketProduct.drawer.createTitle'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialValues.value = await formApi.getValues();
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-3xl">
    <Form />
  </Drawer>
</template>

<style scoped>
:deep(.product-form__upload--selected .el-upload--picture-card) {
  display: none;
}
</style>
