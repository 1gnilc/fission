<script setup lang="ts">
import type {
  ImageUploadOptions,
  ImageUploadResult,
} from '@vben/plugins/tiptap';

import type { ContentApi } from '#/api';

import { computed, nextTick, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { useAccess } from '@vben/access';
import { Page, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { VbenTiptap } from '@vben/plugins/tiptap';
import { isEqual } from '@vben/utils';

import {
  ElAlert,
  ElMessage,
  ElMessageBox,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  ContentApi as ContentConstants,
  getAboutUsInfo,
  updateAboutUs,
} from '#/api';
import {
  IMAGE_MAX_SIZE,
  IMAGE_TYPES,
  uploadImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';

import { contentLocaleMessageKeys } from '../message-keys';
import { hasRichTextContent } from '../rich-text';

type BodyForm = Record<ContentApi.Locale, string>;

const EDITOR_HEIGHT =
  'clamp(360px, calc(var(--vben-content-height) - 280px), 580px)';

const { hasAccessByCodes } = useAccess();
const canUpdate = hasAccessByCodes(['content:about-us:update']);
const bodies = ref<BodyForm>(createEmptyBodies());
const initialBodies = ref<BodyForm>();
const activeLocale = ref<ContentApi.Locale>('en-US');
const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const pendingBodyUploads = ref(0);
const bodyUploadFailed = ref(false);
const dirty = computed(
  () =>
    initialBodies.value !== undefined &&
    !isEqual(bodies.value, initialBodies.value),
);

const bodyImageUpload: ImageUploadOptions = {
  accept: IMAGE_TYPES.join(','),
  maxSize: IMAGE_MAX_SIZE,
  onUploadError: () =>
    ElMessage.error($t('page.aboutUs.messages.bodyImageUploadFailed')),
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

function createEmptyBodies(): BodyForm {
  return {
    'en-US': '',
    'ha-NG': '',
    'yo-NG': '',
  };
}

function toVariants() {
  return ContentConstants.Locales.filter((locale) =>
    hasRichTextContent(bodies.value[locale]),
  ).map((locale) => ({ body: bodies.value[locale], locale }));
}

async function load() {
  loading.value = true;
  loadFailed.value = false;
  initialBodies.value = undefined;
  pendingBodyUploads.value = 0;
  bodyUploadFailed.value = false;
  activeLocale.value = 'en-US';
  try {
    const nextBodies = createEmptyBodies();
    for (const variant of await getAboutUsInfo()) {
      nextBodies[variant.locale] = variant.body;
    }
    bodies.value = nextBodies;
    await nextTick();
    initialBodies.value = { ...nextBodies };
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!canUpdate) return;
  if (!hasRichTextContent(bodies.value['en-US'])) {
    activeLocale.value = 'en-US';
    ElMessage.error($t('page.aboutUs.validation.englishRequired'));
    return;
  }
  if (pendingBodyUploads.value > 0) {
    ElMessage.warning($t('page.aboutUs.validation.uploadPending'));
    return;
  }
  if (bodyUploadFailed.value) {
    ElMessage.error($t('page.aboutUs.messages.bodyImageUploadFailed'));
    return;
  }
  if (!dirty.value) return;

  saving.value = true;
  try {
    await updateAboutUs({ variants: toVariants() });
    initialBodies.value = { ...bodies.value };
    ElMessage.success($t('page.aboutUs.messages.saveSuccess'));
  } finally {
    saving.value = false;
  }
}

onBeforeRouteLeave(async () => {
  if (!dirty.value) return true;
  try {
    await ElMessageBox.confirm(
      $t('page.rbacCommon.unsavedConfirm'),
      $t('page.rbacCommon.unsavedTitle'),
      {
        cancelButtonText: $t('page.rbacCommon.keepEditing'),
        confirmButtonText: $t('page.rbacCommon.discard'),
        type: 'warning',
      },
    );
    return true;
  } catch {
    return false;
  }
});

onMounted(load);
</script>

<template>
  <Page>
    <section class="about-us-management">
      <header class="about-us-management__header">
        <h1 class="about-us-management__title">
          {{ $t('page.aboutUs.title') }}
        </h1>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.aboutUs.messages.loadFailed')"
        type="error"
        show-icon
      >
        <VbenButton size="sm" variant="outline" @click="load">
          <IconifyIcon icon="lucide:refresh-cw" class="mr-2 size-4" />
          {{ $t('page.aboutUs.actions.retry') }}
        </VbenButton>
      </ElAlert>

      <div v-else v-loading="loading" class="about-us-management__editor">
        <ElTabs v-model="activeLocale">
          <ElTabPane
            v-for="locale in ContentConstants.Locales"
            :key="locale"
            :label="$t(contentLocaleMessageKeys[locale])"
            :name="locale"
          >
            <div class="about-us-management__label">
              {{ $t('page.aboutUs.form.body') }}
            </div>
            <VbenTiptap
              v-model="bodies[locale]"
              :editable="canUpdate"
              :image-upload="bodyImageUpload"
              :max-height="EDITOR_HEIGHT"
              :min-height="EDITOR_HEIGHT"
              :placeholder="$t('page.aboutUs.form.bodyPlaceholder')"
            />
          </ElTabPane>
        </ElTabs>

        <div class="about-us-management__actions">
          <VbenButton
            v-access:code="'content:about-us:update'"
            :disabled="loading"
            :loading="saving"
            @click="save"
          >
            {{ $t('page.aboutUs.actions.save') }}
          </VbenButton>
        </div>
      </div>
    </section>
  </Page>
</template>

<style scoped>
.about-us-management {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 240px;
  padding: 20px;
  background: hsl(var(--card));
  border-radius: 8px;
}

.about-us-management__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.about-us-management__title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.about-us-management__editor {
  min-height: 200px;
}

.about-us-management__label {
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 500;
}

.about-us-management__actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}
</style>
