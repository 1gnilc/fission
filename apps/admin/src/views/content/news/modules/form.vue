<script setup lang="ts">
import type { UploadFile, UploadFiles, UploadUserFile } from 'element-plus';

import type {
  ImageUploadOptions,
  ImageUploadResult,
} from '@vben/plugins/tiptap';

import type { VbenFormSchema } from '#/adapter/form';
import type { ContentApi } from '#/api';

import { h, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { VbenTiptap } from '@vben/plugins/tiptap';
import { formatDateTime, isEqual, toUtcInstant } from '@vben/utils';

import { ElInput, ElMessage, ElTabPane, ElTabs } from 'element-plus';

import { useVbenForm } from '#/adapter/form';
import { ContentApi as ContentConstants, createNews, updateNews } from '#/api';
import {
  IMAGE_MAX_SIZE,
  IMAGE_TYPES,
  uploadImage,
  validateImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

export interface NewsFormDrawerData {
  row?: ContentApi.News;
}

interface NewsFieldsForm {
  coverImageObjectKey: string;
  files: UploadUserFile[];
  id?: string;
  publicationTime: string;
}

type VariantForm = Record<ContentApi.Locale, { body: string; title: string }>;

const emit = defineEmits<{ success: [] }>();
const variants = ref<VariantForm>(createEmptyVariants());
const initialFields = ref<NewsFieldsForm>();
const initialVariants = ref<VariantForm>();
const activeLocale = ref<ContentApi.Locale>('en-US');
const pendingBodyUploads = ref(0);
const bodyUploadFailed = ref(false);
const saved = ref(false);

const bodyImageUpload: ImageUploadOptions = {
  accept: IMAGE_TYPES.join(','),
  maxSize: IMAGE_MAX_SIZE,
  onUploadError: () =>
    ElMessage.error($t('page.news.messages.bodyImageUploadFailed')),
  async upload(file): Promise<ImageUploadResult> {
    pendingBodyUploads.value++;
    try {
      const image = await uploadImage(file);
      bodyUploadFailed.value = false;
      return { objectKey: image.objectKey, url: image.url };
    } catch (error) {
      bodyUploadFailed.value = true;
      throw error;
    } finally {
      pendingBodyUploads.value--;
    }
  },
};

function createEmptyVariants(): VariantForm {
  return {
    'en-US': { body: '', title: '' },
    'ha-NG': { body: '', title: '' },
    'yo-NG': { body: '', title: '' },
  };
}

function onFileChange(file: UploadFile, files: UploadFiles) {
  if (!file.raw) return;
  try {
    validateImage(file.raw);
  } catch {
    if (file.url?.startsWith('blob:')) URL.revokeObjectURL(file.url);
    files.splice(0);
    void formApi.setFieldValue('files', [], false);
    ElMessage.error($t('page.news.validation.coverInvalid'));
  }
}

const schema: VbenFormSchema<NewsFieldsForm>[] = [
  { component: 'Input', fieldName: 'id', hide: true },
  { component: 'Input', fieldName: 'coverImageObjectKey', hide: true },
  {
    component: 'Upload',
    componentProps: {
      accept: IMAGE_TYPES.join(','),
      autoUpload: false,
      limit: 1,
      listType: 'picture-card',
      onChange: onFileChange,
      onExceed: () => ElMessage.warning($t('page.news.validation.singleImage')),
    },
    defaultValue: [],
    dependencies: {
      resolve: ({ values }) => ({
        componentProps: {
          class: values.files?.length ? 'news-form__upload--selected' : '',
        },
      }),
      triggerFields: ['files'],
    },
    description: $t('page.news.form.coverHint'),
    fieldName: 'files',
    formItemClass: 'col-span-full',
    label: $t('page.news.form.cover'),
    renderComponentContent: () => ({
      default: () =>
        h(IconifyIcon, {
          'aria-label': $t('page.news.actions.selectImage'),
          class: 'size-6',
          icon: 'lucide:plus',
        }),
    }),
  },
  {
    component: 'DatePicker',
    componentProps: {
      format: 'YYYY-MM-DD HH:mm:ss',
      type: 'datetime',
      valueFormat: 'YYYY-MM-DD HH:mm:ss',
    },
    fieldName: 'publicationTime',
    formItemClass: 'col-span-full',
    label: $t('page.news.form.publicationTime'),
    rules: 'required',
  },
];

const [Form, formApi] = useVbenForm<NewsFieldsForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

function hasBodyContent(body: string) {
  const template = document.createElement('template');
  template.innerHTML = body;
  return Boolean(
    template.content.textContent?.trim() ||
    template.content.querySelector('img'),
  );
}

function validateVariants() {
  for (const locale of ContentConstants.Locales) {
    const variant = variants.value[locale];
    const hasTitle = variant.title.trim().length > 0;
    const hasBody = hasBodyContent(variant.body);
    if (locale === 'en-US' ? !hasTitle || !hasBody : hasTitle !== hasBody) {
      activeLocale.value = locale;
      ElMessage.error($t('page.news.validation.variantIncomplete'));
      return false;
    }
  }
  return true;
}

function toVariants() {
  return ContentConstants.Locales.filter(
    (locale) => locale === 'en-US' || variants.value[locale].title.trim(),
  ).map((locale) => ({ locale, ...variants.value[locale] }));
}

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      !isEqual(await formApi.getValues(), initialFields.value) ||
        !isEqual(variants.value, initialVariants.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid || !validateVariants()) return;
    if (pendingBodyUploads.value > 0) {
      ElMessage.warning($t('page.news.validation.uploadPending'));
      return;
    }
    if (bodyUploadFailed.value) {
      ElMessage.error($t('page.news.messages.bodyImageUploadFailed'));
      return;
    }
    const values = await formApi.getValues();
    const coverFile = values.files[0]?.raw;
    if (!coverFile && !values.coverImageObjectKey) {
      ElMessage.error($t('page.news.validation.coverRequired'));
      return;
    }
    const publicationTime = toUtcInstant(values.publicationTime);
    if (!publicationTime) return;

    drawerApi.lock();
    try {
      const uploaded = coverFile ? await uploadImage(coverFile) : undefined;
      const data = {
        coverImageObjectKey: uploaded?.objectKey ?? values.coverImageObjectKey,
        publicationTime,
        variants: toVariants(),
      };
      await (values.id ? updateNews(values.id, data) : createNews(data));
      saved.value = true;
      ElMessage.success($t('page.news.messages.saveSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    saved.value = false;
    pendingBodyUploads.value = 0;
    bodyUploadFailed.value = false;
    activeLocale.value = 'en-US';
    const { row } = drawerApi.getData<NewsFormDrawerData>();
    const values: NewsFieldsForm = {
      coverImageObjectKey: row?.coverImageObjectKey ?? '',
      files: row?.coverImageUrl
        ? [{ name: row.coverImageObjectKey, url: row.coverImageUrl }]
        : [],
      id: row?.id,
      publicationTime: row ? formatDateTime(row.publicationTime) : '',
    };
    const nextVariants = createEmptyVariants();
    for (const variant of row?.variants ?? []) {
      nextVariants[variant.locale] = {
        body: variant.body,
        title: variant.title,
      };
    }
    variants.value = nextVariants;
    drawerApi.setState({
      title: row
        ? $t('page.news.drawer.editTitle')
        : $t('page.news.drawer.createTitle'),
    });
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initialFields.value = structuredClone(values);
    initialVariants.value = structuredClone(nextVariants);
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-4xl">
    <Form />

    <ElTabs v-model="activeLocale" class="news-form__locales mt-5">
      <ElTabPane
        v-for="locale in ContentConstants.Locales"
        :key="locale"
        :label="$t(`page.contentCommon.locales.${locale}`)"
        :name="locale"
      >
        <label class="news-form__label" :for="`news-title-${locale}`">
          {{ $t('page.news.form.title') }}
        </label>
        <ElInput
          :id="`news-title-${locale}`"
          v-model="variants[locale].title"
          maxlength="255"
          show-word-limit
        />
        <div class="news-form__label mt-4">{{ $t('page.news.form.body') }}</div>
        <VbenTiptap
          v-model="variants[locale].body"
          :image-upload="bodyImageUpload"
          :placeholder="$t('page.news.form.bodyPlaceholder')"
        />
      </ElTabPane>
    </ElTabs>
  </Drawer>
</template>

<style scoped>
.news-form__label {
  display: block;
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 500;
}

:deep(.news-form__upload--selected .el-upload--picture-card) {
  display: none;
}
</style>
