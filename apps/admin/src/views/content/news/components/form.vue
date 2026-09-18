<script setup lang="ts">
import type { UploadFile, UploadFiles, UploadUserFile } from 'element-plus';

import type { VbenFormSchema } from '#/adapter/form';
import type { ContentApi } from '#/api/content';

import { h, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { VbenTiptap } from '@vben/plugins/tiptap';
import { formatDateTime, isEqual, toUtcInstant } from '@vben/utils';

import { ElInput, ElMessage, ElTabPane, ElTabs } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm } from '#/adapter/form';
import {
  ContentApi as ContentConstants,
  createNews,
  updateNews,
} from '#/api/content';
import {
  IMAGE_TYPES,
  uploadImage,
  validateImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';

import { useBodyImageUpload } from '../../body-image-upload';
import { contentLocaleMessageKeys } from '../../message-keys';
import { hasRichTextContent } from '../../rich-text';

/** 新闻创建或编辑抽屉的初始数据。 */
export interface NewsFormDrawerData {
  /** 待编辑的新闻记录；省略时创建新记录。 */
  row?: ContentApi.News;
}

/** 新闻封面及发布时间表单；语言标题和正文独立保存。 */
interface NewsFieldsForm {
  /** 新闻封面受管图片对象键。 */
  coverImageObjectKey: string;
  /** 当前封面上传或展示文件列表，最多一张。 */
  files: UploadUserFile[];
  /** 被编辑的新闻 ID；创建时省略。 */
  id?: string;
  /** 编辑器中的本地发布时间文本，提交前转换为 UTC Instant。 */
  publicationTime: string;
}

/** 新闻按语言组织的标题和正文草稿；未填写的可选语言为空字符串。 */
type VariantForm = Record<
  ContentApi.Locale,
  {
    /** 该语言的富文本正文草稿。 */
    body: string;
    /** 该语言的标题草稿。 */
    title: string;
  }
>;

const emit = defineEmits<{ success: [] }>();
const variants = ref<VariantForm>(createEmptyVariants());
const initialFields = ref<NewsFieldsForm>();
const initialVariants = ref<VariantForm>();
const activeLocale = ref<ContentApi.Locale>('en-US');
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

const bodyImages = useBodyImageUpload({
  failed: 'news.messages.bodyImageUploadFailed',
  pending: 'news.validation.uploadPending',
});

function createEmptyVariants(): VariantForm {
  return {
    'en-US': { body: '', title: '' },
    'ha-NG': { body: '', title: '' },
    'yo-NG': { body: '', title: '' },
  };
}

function onFileChange(file: UploadFile, files: UploadFiles) {
  uploadedImage = undefined;
  if (!file.raw) return;
  try {
    validateImage(file.raw);
  } catch {
    if (file.url?.startsWith('blob:')) URL.revokeObjectURL(file.url);
    files.splice(0);
    void formApi.setFieldValue('files', [], false);
    ElMessage.error($t('news.validation.coverInvalid'));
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
      onRemove: () => {
        uploadedImage = undefined;
      },
      onExceed: () => ElMessage.warning($t('news.validation.singleImage')),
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
    description: $t('news.form.coverHint'),
    fieldName: 'files',
    formItemClass: 'col-span-full',
    label: $t('news.form.cover'),
    renderComponentContent: () => ({
      default: () =>
        h(IconifyIcon, {
          'aria-label': $t('news.actions.selectImage'),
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
    label: $t('news.form.publicationTime'),
    rules: 'required',
  },
];

const [Form, formApi] = useVbenForm<NewsFieldsForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

function validateVariants() {
  for (const locale of ContentConstants.Locales) {
    const variant = variants.value[locale];
    const hasTitle = variant.title.trim().length > 0;
    const hasBody = hasRichTextContent(variant.body);
    if (locale === 'en-US' ? !hasTitle || !hasBody : hasTitle !== hasBody) {
      activeLocale.value = locale;
      ElMessage.error($t('news.validation.variantIncomplete'));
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
    return confirmDiscardChanges(
      !isEqual(await formApi.getValues(), initialFields.value) ||
        !isEqual(variants.value, initialVariants.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid || !validateVariants()) return;
    if (!bodyImages.validateBeforeSubmit()) return;
    const values = await formApi.getValues();
    const coverFile = values.files[0]?.raw;
    if (!coverFile && !values.coverImageObjectKey) {
      ElMessage.error($t('news.validation.coverRequired'));
      return;
    }
    const publicationTime = toUtcInstant(values.publicationTime);
    if (!publicationTime) return;

    drawerApi.lock();
    try {
      let coverImageObjectKey = values.coverImageObjectKey;
      if (coverFile) {
        if (!uploadedImage || uploadedImage.fileUid !== coverFile.uid) {
          const image = await uploadImage(coverFile);
          uploadedImage = {
            fileUid: coverFile.uid,
            objectKey: image.objectKey,
          };
        }
        coverImageObjectKey = uploadedImage.objectKey;
      }
      const data = {
        coverImageObjectKey,
        publicationTime,
        variants: toVariants(),
      };
      await (values.id ? updateNews(values.id, data) : createNews(data));
      saved.value = true;
      ElMessage.success($t('news.messages.saveSuccess'));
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
    bodyImages.reset();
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
      title: row ? $t('news.drawer.editTitle') : $t('news.drawer.createTitle'),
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
        :label="$t(contentLocaleMessageKeys[locale])"
        :name="locale"
      >
        <label class="news-form__label" :for="`news-title-${locale}`">
          {{ $t('news.form.title') }}
        </label>
        <ElInput
          :id="`news-title-${locale}`"
          v-model="variants[locale].title"
          maxlength="255"
          show-word-limit
        />
        <div class="news-form__label mt-4">{{ $t('news.form.body') }}</div>
        <VbenTiptap
          v-model="variants[locale].body"
          :image-upload="bodyImages.options"
          :placeholder="$t('news.form.bodyPlaceholder')"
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
