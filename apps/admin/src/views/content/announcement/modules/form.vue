<script setup lang="ts">
import type {
  ImageUploadOptions,
  ImageUploadResult,
} from '@vben/plugins/tiptap';

import type { ContentApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer, VbenButton } from '@vben/common-ui';
import { VbenTiptap } from '@vben/plugins/tiptap';
import { isEqual } from '@vben/utils';

import {
  ElAlert,
  ElInput,
  ElMessage,
  ElRadio,
  ElRadioGroup,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  ContentApi as ContentConstants,
  createAnnouncement,
  getAnnouncementInfo,
  updateAnnouncement,
} from '#/api';
import {
  IMAGE_MAX_SIZE,
  IMAGE_TYPES,
  uploadImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import {
  announcementScopeMessageKeys,
  contentLocaleMessageKeys,
} from '../../message-keys';
import { hasRichTextContent } from '../../rich-text';
import RecipientSelector from './recipient-selector.vue';

export interface AnnouncementFormDrawerData {
  row?: Pick<ContentApi.Announcement, 'enabled' | 'id'>;
}

type VariantForm = Record<ContentApi.Locale, { body: string; title: string }>;

interface AnnouncementFormSnapshot {
  scope?: ContentApi.AnnouncementScope;
  recipientIds: string[];
  variants: VariantForm;
}

const emit = defineEmits<{ success: [] }>();
const announcementId = ref<string>();
const announcementEnabled = ref(false);
const scope = ref<ContentApi.AnnouncementScope>();
const recipients = ref<ContentApi.AnnouncementRecipient[]>([]);
const variants = ref<VariantForm>(createEmptyVariants());
const initialState = ref<AnnouncementFormSnapshot>();
const activeLocale = ref<ContentApi.Locale>('en-US');
const pendingBodyUploads = ref(0);
const bodyUploadFailed = ref(false);
const loadingDetail = ref(false);
const loadFailed = ref(false);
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

function cloneVariants(value: VariantForm): VariantForm {
  return {
    'en-US': { ...value['en-US'] },
    'ha-NG': { ...value['ha-NG'] },
    'yo-NG': { ...value['yo-NG'] },
  };
}

function createSnapshot(): AnnouncementFormSnapshot {
  return {
    scope: scope.value,
    recipientIds: recipients.value.map((recipient) => recipient.id).toSorted(),
    variants: cloneVariants(variants.value),
  };
}

function validateVariants() {
  for (const locale of ContentConstants.Locales) {
    const variant = variants.value[locale];
    const hasTitle = variant.title.trim().length > 0;
    const hasBody = hasRichTextContent(variant.body);
    if (locale === 'en-US' ? !hasTitle || !hasBody : hasTitle !== hasBody) {
      activeLocale.value = locale;
      ElMessage.error($t('page.announcement.validation.variantIncomplete'));
      return false;
    }
  }
  return true;
}

function validateScope() {
  if (!scope.value) {
    ElMessage.error($t('page.announcement.validation.scopeRequired'));
    return false;
  }
  if (
    scope.value === 'SPECIFIC_CUSTOMERS' &&
    (recipients.value.length === 0 ||
      recipients.value.length > ContentConstants.AnnouncementRecipientLimit)
  ) {
    ElMessage.error(
      $t('page.announcement.validation.recipientsRequired', {
        count: ContentConstants.AnnouncementRecipientLimit,
      }),
    );
    return false;
  }
  return true;
}

function toVariants() {
  return ContentConstants.Locales.filter(
    (locale) => locale === 'en-US' || variants.value[locale].title.trim(),
  ).map((locale) => ({ locale, ...variants.value[locale] }));
}

function onScopeChange(value: boolean | number | string | undefined) {
  if (value !== 'ALL_CUSTOMERS' && value !== 'SPECIFIC_CUSTOMERS') return;
  scope.value = value;
  if (value === 'ALL_CUSTOMERS') recipients.value = [];
}

async function loadDetail() {
  if (!announcementId.value) return;
  loadingDetail.value = true;
  loadFailed.value = false;
  drawerApi.setState({ loading: true });
  try {
    const detail = await getAnnouncementInfo(announcementId.value);
    announcementEnabled.value = detail.enabled;
    scope.value = detail.scope;
    recipients.value = [...detail.recipients];
    const nextVariants = createEmptyVariants();
    for (const variant of detail.variants) {
      nextVariants[variant.locale] = {
        body: variant.body,
        title: variant.title,
      };
    }
    variants.value = nextVariants;
    await nextTick();
    initialState.value = createSnapshot();
  } catch {
    loadFailed.value = true;
  } finally {
    loadingDetail.value = false;
    drawerApi.setState({ loading: false });
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      initialState.value !== undefined &&
        !isEqual(createSnapshot(), initialState.value),
    );
  },
  async onConfirm() {
    if (loadingDetail.value || loadFailed.value) return;
    if (!validateVariants() || !validateScope()) return;
    if (pendingBodyUploads.value > 0) {
      ElMessage.warning($t('page.announcement.validation.uploadPending'));
      return;
    }
    if (bodyUploadFailed.value) {
      ElMessage.error($t('page.announcement.messages.bodyImageUploadFailed'));
      return;
    }

    const selectedScope = scope.value;
    if (!selectedScope) return;
    const data = {
      scope: selectedScope,
      recipientIds:
        selectedScope === 'SPECIFIC_CUSTOMERS'
          ? recipients.value.map((recipient) => recipient.id)
          : [],
      variants: toVariants(),
    };

    drawerApi.lock();
    try {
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
    loadFailed.value = false;
    initialState.value = undefined;
    scope.value = undefined;
    recipients.value = [];
    variants.value = createEmptyVariants();
    const { row } = drawerApi.getData<AnnouncementFormDrawerData>();
    announcementId.value = row?.id;
    announcementEnabled.value = row?.enabled ?? false;
    drawerApi.setState({
      title: row
        ? $t('page.announcement.drawer.editTitle')
        : $t('page.announcement.drawer.createTitle'),
    });
    if (row) {
      await loadDetail();
    } else {
      await nextTick();
      initialState.value = createSnapshot();
    }
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-5xl">
    <ElAlert
      v-if="loadFailed"
      :title="$t('page.announcement.messages.detailLoadFailed')"
      type="error"
      show-icon
    >
      <VbenButton size="sm" variant="outline" @click="loadDetail">
        {{ $t('page.announcement.actions.retry') }}
      </VbenButton>
    </ElAlert>

    <template v-else>
      <div class="announcement-form__scope">
        <div class="announcement-form__label">
          {{ $t('page.announcement.form.scope') }}
        </div>
        <ElRadioGroup
          :disabled="announcementEnabled"
          :model-value="scope"
          @update:model-value="onScopeChange"
        >
          <ElRadio
            v-for="value in ContentConstants.AnnouncementScopes"
            :key="value"
            :value="value"
          >
            {{ $t(announcementScopeMessageKeys[value]) }}
          </ElRadio>
        </ElRadioGroup>
        <p v-if="announcementEnabled" class="announcement-form__hint">
          {{ $t('page.announcement.form.enabledScopeHint') }}
        </p>
      </div>

      <RecipientSelector
        v-if="scope === 'SPECIFIC_CUSTOMERS'"
        v-model="recipients"
      />

      <ElTabs v-model="activeLocale" class="announcement-form__locales mt-5">
        <ElTabPane
          v-for="locale in ContentConstants.Locales"
          :key="locale"
          :label="$t(contentLocaleMessageKeys[locale])"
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
    </template>
  </Drawer>
</template>

<style scoped>
.announcement-form__scope {
  padding: 16px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
}

.announcement-form__label {
  display: block;
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 500;
}

.announcement-form__hint {
  margin: 8px 0 0;
  font-size: 13px;
  color: hsl(var(--muted-foreground));
}
</style>
