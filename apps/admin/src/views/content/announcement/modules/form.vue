<script setup lang="ts">
import type {
  ImageUploadOptions,
  ImageUploadResult,
} from '@vben/plugins/tiptap';

import type { ContentApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { VbenTiptap } from '@vben/plugins/tiptap';
import { isEqual } from '@vben/utils';

import { ElInput, ElMessage, ElTabPane, ElTabs } from 'element-plus';

import {
  ContentApi as ContentConstants,
  createAnnouncement,
  updateAnnouncement,
} from '#/api';
import {
  IMAGE_MAX_SIZE,
  IMAGE_TYPES,
  uploadImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

export interface AnnouncementFormDrawerData {
  row?: ContentApi.Announcement;
}

type VariantForm = Record<ContentApi.Locale, { body: string; title: string }>;

const emit = defineEmits<{ success: [] }>();
const announcementId = ref<string>();
const variants = ref<VariantForm>(createEmptyVariants());
const initialVariants = ref<VariantForm>();
const activeLocale = ref<ContentApi.Locale>('en-US');
const pendingBodyUploads = ref(0);
const bodyUploadFailed = ref(false);
const saved = ref(false);

const bodyImageUpload: ImageUploadOptions = {
  accept: IMAGE_TYPES.join(','),
  maxSize: IMAGE_MAX_SIZE,
  onUploadError: () =>
    ElMessage.error($t('page.announcement.messages.bodyImageUploadFailed')),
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
      ElMessage.error($t('page.announcement.validation.variantIncomplete'));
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
    return confirmDrawerClose(!isEqual(variants.value, initialVariants.value));
  },
  async onConfirm() {
    if (!validateVariants()) return;
    if (pendingBodyUploads.value > 0) {
      ElMessage.warning($t('page.announcement.validation.uploadPending'));
      return;
    }
    if (bodyUploadFailed.value) {
      ElMessage.error($t('page.announcement.messages.bodyImageUploadFailed'));
      return;
    }

    drawerApi.lock();
    try {
      const data = { variants: toVariants() };
      await (announcementId.value
        ? updateAnnouncement(announcementId.value, data)
        : createAnnouncement(data));
      saved.value = true;
      ElMessage.success($t('page.announcement.messages.saveSuccess'));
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
    const { row } = drawerApi.getData<AnnouncementFormDrawerData>();
    announcementId.value = row?.id;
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
        ? $t('page.announcement.drawer.editTitle')
        : $t('page.announcement.drawer.createTitle'),
    });
    await nextTick();
    initialVariants.value = structuredClone(nextVariants);
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-4xl">
    <ElTabs v-model="activeLocale" class="announcement-form__locales">
      <ElTabPane
        v-for="locale in ContentConstants.Locales"
        :key="locale"
        :label="$t(`page.contentCommon.locales.${locale}`)"
        :name="locale"
      >
        <label
          class="announcement-form__label"
          :for="`announcement-title-${locale}`"
        >
          {{ $t('page.announcement.form.title') }}
        </label>
        <ElInput
          :id="`announcement-title-${locale}`"
          v-model="variants[locale].title"
          maxlength="255"
          show-word-limit
        />
        <div class="announcement-form__label mt-4">
          {{ $t('page.announcement.form.body') }}
        </div>
        <VbenTiptap
          v-model="variants[locale].body"
          :image-upload="bodyImageUpload"
          :placeholder="$t('page.announcement.form.bodyPlaceholder')"
        />
      </ElTabPane>
    </ElTabs>
  </Drawer>
</template>

<style scoped>
.announcement-form__label {
  display: block;
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 500;
}
</style>
