<script setup lang="ts">
import type { UploadFile, UploadFiles, UploadUserFile } from 'element-plus';

import type { VbenFormSchema } from '#/adapter/form';
import type { ContentApi } from '#/api/content';

import { h, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { isEqual } from '@vben/utils';

import { ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm } from '#/adapter/form';
import { createBanner, updateBanner } from '#/api/content';
import {
  IMAGE_TYPES,
  uploadImage,
  validateImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';

export interface BannerFormDrawerData {
  row?: ContentApi.Banner;
}

interface BannerForm {
  files: UploadUserFile[];
  id?: string;
  imageObjectKey: string;
  sort: number;
}

const emit = defineEmits<{ success: [] }>();
const initialValues = ref<BannerForm>();
const saved = ref(false);
let uploadedImage: undefined | { fileUid: number; objectKey: string };

function onFileChange(file: UploadFile, files: UploadFiles) {
  uploadedImage = undefined;
  if (!file.raw) return;
  try {
    validateImage(file.raw);
  } catch {
    if (file.url?.startsWith('blob:')) URL.revokeObjectURL(file.url);
    files.splice(0);
    void formApi.setFieldValue('files', [], false);
    ElMessage.error($t('page.banner.validation.imageInvalid'));
  }
}

const schema: VbenFormSchema<BannerForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  { component: 'Input', fieldName: 'imageObjectKey', hide: true },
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
        ElMessage.warning($t('page.banner.validation.singleImage')),
    },
    defaultValue: [],
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: {
          class: values.files?.length ? 'banner-form__upload--selected' : '',
        },
      }),
      triggerFields: ['files'],
    },
    description: $t('page.banner.form.imageHint'),
    fieldName: 'files',
    formItemClass: 'col-span-full',
    label: $t('page.banner.form.image'),
    renderComponentContent: () => ({
      default: () =>
        h(IconifyIcon, {
          'aria-label': $t('page.banner.actions.selectImage'),
          class: 'size-6',
          icon: 'lucide:plus',
        }),
    }),
  },
  {
    component: 'InputNumber',
    componentProps: { min: 0, precision: 0 },
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: { disabled: !values.id, min: 0, precision: 0 },
      }),
      triggerFields: ['id'],
    },
    defaultValue: 0,
    fieldName: 'sort',
    label: $t('page.banner.form.sort'),
    rules: 'selectRequired',
  },
];

const [Form, formApi] = useVbenForm<BannerForm>({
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
    const values = await formApi.getValues<BannerForm>();
    const file = values.files[0]?.raw;
    if (!file && !values.imageObjectKey) {
      ElMessage.error($t('page.banner.validation.imageRequired'));
      return;
    }

    drawerApi.lock();
    try {
      let imageObjectKey = values.imageObjectKey;
      if (file) {
        if (!uploadedImage || uploadedImage.fileUid !== file.uid) {
          const image = await uploadImage(file);
          uploadedImage = { fileUid: file.uid, objectKey: image.objectKey };
        }
        imageObjectKey = uploadedImage.objectKey;
      }
      const data = {
        imageObjectKey,
        sort: values.id ? values.sort : 0,
      };
      await (values.id ? updateBanner(values.id, data) : createBanner(data));
      saved.value = true;
      ElMessage.success($t('page.banner.messages.saveSuccess'));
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
    const { row } = drawerApi.getData<BannerFormDrawerData>();
    const values: BannerForm = {
      files: row?.imageUrl
        ? [{ name: row.imageObjectKey, url: row.imageUrl }]
        : [],
      id: row?.id,
      imageObjectKey: row?.imageObjectKey ?? '',
      sort: row?.sort ?? 0,
    };
    drawerApi.setState({
      title: row
        ? $t('page.banner.drawer.editTitle')
        : $t('page.banner.drawer.createTitle'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialValues.value = structuredClone(values);
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-xl">
    <Form />
  </Drawer>
</template>

<style scoped>
:deep(.banner-form__upload--selected .el-upload--picture-card) {
  display: none;
}
</style>
