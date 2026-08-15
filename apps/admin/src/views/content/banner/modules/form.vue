<script setup lang="ts">
import type { UploadFile, UploadFiles, UploadUserFile } from 'element-plus';

import type { VbenFormSchema } from '#/adapter/form';
import type { ContentApi } from '#/api';

import { computed, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElImage, ElMessage } from 'element-plus';

import { useVbenForm } from '#/adapter/form';
import { createBanner, updateBanner } from '#/api';
import {
  IMAGE_TYPES,
  uploadImage,
  validateImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

export interface BannerFormDrawerData {
  row?: ContentApi.Banner;
}

interface BannerForm {
  files: UploadUserFile[];
  id?: string;
  imageObjectKey: string;
  imageUrl: string;
  sort: number;
}

const emit = defineEmits<{ success: [] }>();
const initialValues = ref<BannerForm>();
const currentValues = ref<BannerForm>();
const saved = ref(false);

const imageUrl = computed(() => currentValues.value?.imageUrl ?? '');

function onFileChange(file: UploadFile, files: UploadFiles) {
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
  { component: 'Input', fieldName: 'imageUrl', hide: true },
  {
    component: 'Upload',
    componentProps: {
      accept: IMAGE_TYPES.join(','),
      autoUpload: false,
      limit: 1,
      listType: 'picture-card',
      onChange: onFileChange,
      onExceed: () =>
        ElMessage.warning($t('page.banner.validation.singleImage')),
    },
    defaultValue: [],
    description: $t('page.banner.form.imageHint'),
    fieldName: 'files',
    formItemClass: 'col-span-full',
    label: $t('page.banner.form.image'),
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
  handleValuesChange(values) {
    currentValues.value = {
      files: values.files ?? [],
      id: values.id,
      imageObjectKey: values.imageObjectKey ?? '',
      imageUrl: values.imageUrl ?? '',
      sort: values.sort ?? 0,
    };
  },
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
    const values = await formApi.getValues<BannerForm>();
    const file = values.files[0]?.raw;
    if (!file && !values.imageObjectKey) {
      ElMessage.error($t('page.banner.validation.imageRequired'));
      return;
    }

    drawerApi.lock();
    try {
      const uploaded = file ? await uploadImage(file) : undefined;
      const data = {
        imageObjectKey: uploaded?.objectKey ?? values.imageObjectKey,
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
    if (!open) return;
    saved.value = false;
    const { row } = drawerApi.getData<BannerFormDrawerData>();
    const values: BannerForm = {
      files: [],
      id: row?.id,
      imageObjectKey: row?.imageObjectKey ?? '',
      imageUrl: row?.imageUrl ?? '',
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
    currentValues.value = structuredClone(values);
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-xl">
    <ElImage
      v-if="imageUrl"
      class="banner-form__preview mb-4"
      fit="cover"
      :src="imageUrl"
      :alt="$t('page.banner.form.currentImage')"
    />
    <Form />
  </Drawer>
</template>

<style scoped>
.banner-form__preview {
  width: 100%;
  aspect-ratio: 710 / 276;
  border-radius: 6px;
}
</style>
