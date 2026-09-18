<script setup lang="ts">
import type { ContentApi } from '#/api/content';

import { computed, onBeforeUnmount, ref, watch } from 'vue';

import { VbenButton } from '@vben/common-ui';

import { watchDebounced } from '@vueuse/core';
import {
  ElCheckbox,
  ElInput,
  ElMessage,
  ElPagination,
  ElTag,
} from 'element-plus';

import {
  ContentApi as ContentConstants,
  searchAnnouncementRecipients,
} from '#/api/content';
import { $t } from '#/locales';

/** 公告接收客户选择器当前值。 */
const props = defineProps<{
  /** 当前选择的完整客户身份列表，用于显示区号和手机号并提交 ID。 */
  modelValue: ContentApi.AnnouncementRecipient[];
}>();
const emit = defineEmits<{
  'update:modelValue': [value: ContentApi.AnnouncementRecipient[]];
}>();

const MINIMUM_PREFIX_LENGTH = 4;
const SEARCH_DELAY_MS = 300;
const SELECTED_PAGE_SIZE = 20;

const dialCode = ref('234');
const searchPrefix = ref('');
const candidates = ref<ContentApi.AnnouncementRecipient[]>([]);
const searching = ref(false);
const searchFailed = ref(false);
const selectedPage = ref(1);
let searchVersion = 0;

const selectedIds = computed(
  () => new Set(props.modelValue.map((recipient) => recipient.id)),
);
const selectedPageItems = computed(() => {
  const start = (selectedPage.value - 1) * SELECTED_PAGE_SIZE;
  return props.modelValue.slice(start, start + SELECTED_PAGE_SIZE);
});

async function search(
  selectedDialCode: string,
  prefix: string,
  version: number,
) {
  searching.value = true;
  searchFailed.value = false;
  try {
    const result = await searchAnnouncementRecipients(selectedDialCode, prefix);
    if (version === searchVersion) candidates.value = result;
  } catch {
    if (version === searchVersion) searchFailed.value = true;
  } finally {
    if (version === searchVersion) searching.value = false;
  }
}

function normalizePhonePrefix(value: string) {
  return value.replaceAll(/\D/gu, '').slice(0, 15);
}

function normalizeDialCode(value: string) {
  return value.replaceAll(/\D/gu, '').slice(0, 3);
}

/** 输入一变化就撤销旧搜索回写资格，不等防抖后的新请求发出才隔离旧结果。 */
function invalidateSearch() {
  searchVersion++;
  candidates.value = [];
  searchFailed.value = false;
  searching.value = false;
}

function onDialCodeInput(value: string) {
  const normalizedDialCode = normalizeDialCode(value);
  if (normalizedDialCode === dialCode.value) return;
  invalidateSearch();
  dialCode.value = normalizedDialCode;
}

function onSearchInput(value: string) {
  const normalizedPrefix = normalizePhonePrefix(value);
  if (normalizedPrefix === searchPrefix.value) return;
  invalidateSearch();
  searchPrefix.value = normalizedPrefix;
}

function onCandidateChange(
  recipient: ContentApi.AnnouncementRecipient,
  checked: boolean,
) {
  const alreadySelected = selectedIds.value.has(recipient.id);
  if (checked) {
    if (alreadySelected) return;
    if (
      props.modelValue.length >= ContentConstants.AnnouncementRecipientLimit
    ) {
      ElMessage.warning(
        $t('announcement.validation.recipientLimit', {
          count: ContentConstants.AnnouncementRecipientLimit,
        }),
      );
      return;
    }
    emit('update:modelValue', [...props.modelValue, recipient]);
    return;
  }
  if (alreadySelected) removeRecipient(recipient.id);
}

function onCandidateChecked(
  recipient: ContentApi.AnnouncementRecipient,
  value: boolean | number | string,
) {
  onCandidateChange(recipient, value === true);
}

function removeRecipient(recipientId: string) {
  const nextRecipients = props.modelValue.filter(
    (recipient) => recipient.id !== recipientId,
  );
  const lastPage = Math.max(
    1,
    Math.ceil(nextRecipients.length / SELECTED_PAGE_SIZE),
  );
  selectedPage.value = Math.min(selectedPage.value, lastPage);
  emit('update:modelValue', nextRecipients);
}

function retrySearch() {
  const prefix = searchPrefix.value;
  const selectedDialCode = dialCode.value;
  if (!selectedDialCode || prefix.length < MINIMUM_PREFIX_LENGTH) return;
  const version = ++searchVersion;
  void search(selectedDialCode, prefix, version);
}

const stopSearchWatcher = watchDebounced(
  () => [dialCode.value, searchPrefix.value] as const,
  ([selectedDialCode, prefix]) => {
    if (!selectedDialCode || prefix.length < MINIMUM_PREFIX_LENGTH) return;
    void search(selectedDialCode, prefix, searchVersion);
  },
  { debounce: SEARCH_DELAY_MS },
);

watch(
  () => props.modelValue.length,
  (length) => {
    const lastPage = Math.max(1, Math.ceil(length / SELECTED_PAGE_SIZE));
    selectedPage.value = Math.min(selectedPage.value, lastPage);
  },
);

onBeforeUnmount(() => {
  searchVersion++;
  stopSearchWatcher();
});
</script>

<template>
  <section class="announcement-recipient-selector">
    <div class="announcement-recipient-selector__panel">
      <h3 class="announcement-recipient-selector__title">
        {{ $t('announcement.recipients.candidates') }}
      </h3>
      <div class="announcement-recipient-selector__search-fields">
        <div>
          <label
            class="announcement-recipient-selector__label"
            for="announcement-recipient-dial-code"
          >
            {{ $t('announcement.recipients.dialCode') }}
          </label>
          <ElInput
            id="announcement-recipient-dial-code"
            :model-value="dialCode"
            :formatter="normalizeDialCode"
            maxlength="3"
            :parser="normalizeDialCode"
            @update:model-value="onDialCodeInput"
          />
        </div>
        <div>
          <label
            class="announcement-recipient-selector__label"
            for="announcement-recipient-prefix"
          >
            {{ $t('announcement.recipients.phonePrefix') }}
          </label>
          <ElInput
            id="announcement-recipient-prefix"
            :model-value="searchPrefix"
            clearable
            :formatter="normalizePhonePrefix"
            maxlength="15"
            :parser="normalizePhonePrefix"
            :placeholder="$t('announcement.recipients.searchPlaceholder')"
            @update:model-value="onSearchInput"
          />
        </div>
      </div>
      <p class="announcement-recipient-selector__hint">
        {{ $t('announcement.recipients.searchHint') }}
      </p>

      <div
        v-loading="searching"
        class="announcement-recipient-selector__results"
      >
        <template v-if="searchPrefix.length >= MINIMUM_PREFIX_LENGTH">
          <template v-if="searchFailed">
            <p class="announcement-recipient-selector__empty">
              {{ $t('announcement.recipients.searchFailed') }}
            </p>
            <VbenButton size="sm" variant="outline" @click="retrySearch">
              {{ $t('announcement.recipients.retry') }}
            </VbenButton>
          </template>
          <p
            v-else-if="!searching && candidates.length === 0"
            class="announcement-recipient-selector__empty"
          >
            {{ $t('announcement.recipients.noMatches') }}
          </p>
          <ul v-else class="announcement-recipient-selector__candidates">
            <li v-for="candidate in candidates" :key="candidate.id">
              <ElCheckbox
                border
                class="announcement-recipient-selector__candidate"
                :model-value="selectedIds.has(candidate.id)"
                @change="onCandidateChecked(candidate, $event)"
              >
                +{{ candidate.dialCode }} {{ candidate.phone }}
              </ElCheckbox>
            </li>
          </ul>
        </template>
      </div>
    </div>

    <div class="announcement-recipient-selector__panel">
      <h3 class="announcement-recipient-selector__title">
        {{
          $t('announcement.recipients.selected', {
            count: modelValue.length,
          })
        }}
      </h3>
      <p
        v-if="modelValue.length === 0"
        class="announcement-recipient-selector__empty"
      >
        {{ $t('announcement.recipients.noneSelected') }}
      </p>
      <div v-else class="announcement-recipient-selector__selected-tags">
        <ElTag
          v-for="recipient in selectedPageItems"
          :key="recipient.id"
          closable
          disable-transitions
          effect="plain"
          @close="removeRecipient(recipient.id)"
        >
          +{{ recipient.dialCode }} {{ recipient.phone }}
        </ElTag>
      </div>
      <ElPagination
        v-if="modelValue.length > SELECTED_PAGE_SIZE"
        :current-page="selectedPage"
        layout="prev, pager, next"
        :page-size="SELECTED_PAGE_SIZE"
        :total="modelValue.length"
        @current-change="selectedPage = $event"
      />
    </div>
  </section>
</template>

<style scoped>
.announcement-recipient-selector {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-top: 16px;
}

.announcement-recipient-selector__panel {
  min-width: 0;
  padding: 16px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
}

.announcement-recipient-selector__title {
  margin: 0 0 12px;
  font-size: 14px;
  font-weight: 600;
}

.announcement-recipient-selector__label {
  display: block;
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 500;
}

.announcement-recipient-selector__search-fields {
  display: grid;
  grid-template-columns: 96px minmax(0, 1fr);
  gap: 12px;
}

.announcement-recipient-selector__hint,
.announcement-recipient-selector__empty {
  margin: 8px 0;
  font-size: 13px;
  color: hsl(var(--muted-foreground));
}

.announcement-recipient-selector__results {
  min-height: 100px;
}

.announcement-recipient-selector__candidates,
.announcement-recipient-selector__selected-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 0;
  margin: 12px 0;
  list-style: none;
}

.announcement-recipient-selector__candidates {
  align-items: flex-start;
}

.announcement-recipient-selector__candidate {
  max-width: 100%;
  margin-right: 0;
}

.announcement-recipient-selector__selected-tags :deep(.el-tag__content) {
  overflow-wrap: anywhere;
}

@media (max-width: 767px) {
  .announcement-recipient-selector {
    grid-template-columns: 1fr;
  }
}
</style>
