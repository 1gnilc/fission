<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { getPaymentBankPage } from '#/api/core';
import EmptyState from '#/components/empty-state/index.vue';

import {
  appendBankOptions,
  bankAccountDraft,
  bankOptions,
  replaceBankOptions,
} from './model';

type LoadMode = 'append' | 'refresh' | 'replace';

const emit = defineEmits<{ close: [] }>();
const { t } = useI18n();
const query = ref('');
const resultsQuery = ref('');
const error = ref(false);
const loading = ref(false);
const loadMoreError = ref(false);
const loadingMore = ref(false);
const refreshing = ref(false);
const PAGE_SIZE = 30;
const SEARCH_DEBOUNCE_MS = 300;
const currentPage = ref(1);
const finished = ref(false);
const appendDisabled = computed(
  () =>
    loading.value || error.value || query.value.trim() !== resultsQuery.value,
);
let requestSequence = 0;
let requestController: AbortController | undefined;
let searchTimer: ReturnType<typeof setTimeout> | undefined;

function selectBank(paymentBankId: string) {
  if (query.value.trim() !== resultsQuery.value) return;
  bankAccountDraft.paymentBankId = paymentBankId;
  emit('close');
}

function clearSearchTimer() {
  if (searchTimer !== undefined) {
    clearTimeout(searchTimer);
    searchTimer = undefined;
  }
}

function abortActiveRequest() {
  if (requestController) {
    requestSequence++;
    requestController.abort();
    requestController = undefined;
  }
}

async function loadBanks(mode: LoadMode) {
  const replace = mode !== 'append';
  if (!replace && loading.value) return;
  if (replace) clearSearchTimer();
  abortActiveRequest();
  const controller = new AbortController();
  requestController = controller;
  const requestId = ++requestSequence;
  if (replace) loadMoreError.value = false;
  loading.value = true;
  loadingMore.value = !replace;
  refreshing.value = mode === 'refresh';
  error.value = false;
  try {
    const page = await getPaymentBankPage(
      replace ? 1 : currentPage.value,
      PAGE_SIZE,
      query.value.trim() || undefined,
      controller.signal,
    );
    if (requestId !== requestSequence) return;
    if (replace) {
      replaceBankOptions(page.list);
      resultsQuery.value = query.value.trim();
    } else appendBankOptions(page.list);
    currentPage.value = page.currentPage + 1;
    finished.value = page.currentPage >= page.totalPage;
  } catch {
    if (requestId !== requestSequence) return;
    if (replace) error.value = true;
    else loadMoreError.value = true;
  } finally {
    if (requestId === requestSequence) {
      requestController = undefined;
      loading.value = false;
      loadingMore.value = false;
      refreshing.value = false;
    }
  }
}

function loadMore() {
  if (appendDisabled.value) {
    loadingMore.value = false;
    return;
  }
  if (!finished.value) void loadBanks('append');
}

watch(query, () => {
  clearSearchTimer();
  abortActiveRequest();
  currentPage.value = 1;
  finished.value = false;
  loadMoreError.value = false;
  loading.value = true;
  loadingMore.value = false;
  refreshing.value = false;
  error.value = false;
  searchTimer = setTimeout(() => {
    searchTimer = undefined;
    void loadBanks('replace');
  }, SEARCH_DEBOUNCE_MS);
});

onMounted(() => void loadBanks('replace'));
onUnmounted(() => {
  clearSearchTimer();
  requestSequence++;
  requestController?.abort();
  requestController = undefined;
});
</script>

<template>
  <section class="bank-selector" :aria-busy="loading">
    <header class="bank-selector__header">
      <h2>{{ t('bankAccount.selectBankTitle') }}</h2>
      <van-loading v-if="loading" size="16" />
      <button
        type="button"
        :aria-label="t('auth.cancel')"
        @click="emit('close')"
      >
        <van-icon name="cross" aria-hidden="true" />
      </button>
    </header>

    <div class="bank-selector__search-wrap">
      <van-search
        v-model="query"
        class="bank-selector__search"
        clearable
        :placeholder="t('bankAccount.searchBank')"
        shape="round"
      />
    </div>

    <van-pull-refresh v-model="refreshing" @refresh="loadBanks('refresh')">
      <div class="mobile-page__content bank-selector__content">
        <section
          class="bank-selector__section"
          aria-labelledby="all-bank-title"
        >
          <h1 id="all-bank-title" class="bank-selector__title">
            {{
              query.trim()
                ? t('bankAccount.searchResults')
                : t('bankAccount.allBanks')
            }}
          </h1>

          <van-loading v-if="loading && !bankOptions.length" />
          <van-button
            v-else-if="error"
            icon="replay"
            size="small"
            @click="loadBanks('replace')"
          >
            {{ t('bankAccount.retry') }}
          </van-button>
          <van-notice-bar
            v-if="error && bankOptions.length"
            left-icon="warning-o"
            :text="t('bankAccount.loadFailed')"
            wrapable
          />
          <van-list
            v-if="bankOptions.length"
            v-model:error="loadMoreError"
            v-model:loading="loadingMore"
            :disabled="appendDisabled"
            :error-text="t('bankAccount.loadFailed')"
            :finished="finished"
            :finished-text="t('bankAccount.noMore')"
            :immediate-check="false"
            @load="loadMore"
          >
            <div class="bank-selector__list">
              <button
                v-for="bank in bankOptions"
                :key="bank.id"
                class="bank-selector__bank bank-selector__bank--list"
                :class="{
                  'bank-selector__bank--selected':
                    bank.id === bankAccountDraft.paymentBankId,
                }"
                type="button"
                :disabled="query.trim() !== resultsQuery"
                @click="selectBank(bank.id)"
              >
                <span class="bank-selector__bank-mark" aria-hidden="true">
                  {{ bank.name.slice(0, 1) }}
                </span>
                <span class="bank-selector__bank-copy">
                  <strong class="bank-selector__bank-name">
                    {{ bank.name }}
                  </strong>
                </span>
                <van-icon
                  v-if="bank.id === bankAccountDraft.paymentBankId"
                  class="bank-selector__check"
                  name="success"
                  aria-hidden="true"
                />
                <van-icon
                  v-else
                  class="bank-selector__arrow"
                  name="arrow"
                  aria-hidden="true"
                />
              </button>
            </div>
          </van-list>

          <EmptyState
            v-else-if="!loading && !error"
            class="bank-selector__empty"
            :description="t('bankAccount.noBanks')"
            icon="search"
          />
        </section>
      </div>
    </van-pull-refresh>
  </section>
</template>

<style scoped lang="scss">
.bank-selector {
  min-height: 100%;

  &__header {
    position: sticky;
    top: 0;
    z-index: 3;
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 64px;
    padding: 8px var(--page-inset);
    background: var(--color-surface-solid);
  }

  &__header h2 {
    margin: 0;
    font-size: 20px;
    font-weight: 550;
  }

  &__header button {
    width: 44px;
    height: 44px;
    font-size: 20px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__search-wrap {
    position: sticky;
    top: 64px;
    z-index: 2;
    padding: 10px 16px;
    background: var(--color-nav);
    border-top: 1px solid var(--color-border);
  }

  :deep(.van-search.bank-selector__search) {
    padding: 0;
    background: transparent;
  }

  :deep(.van-search__content) {
    min-height: 42px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-card);
  }

  :deep(.van-field) {
    background: transparent;
  }

  :deep(.van-field__control) {
    color: var(--color-text);
  }

  &__content {
    display: grid;
    gap: 24px;
    padding: 20px var(--page-inset) max(24px, env(safe-area-inset-bottom));
  }

  &__section {
    display: grid;
    gap: 12px;
  }

  &__title {
    margin: 0;
    font-size: 15px;
    font-weight: 650;
    line-height: 22px;
    letter-spacing: 0;
  }

  &__list {
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-card);
  }

  &__bank {
    position: relative;
    display: grid;
    align-items: center;
    width: 100%;
    min-width: 0;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: transparent;
    border: 0;

    &--list {
      grid-template-columns: 38px minmax(0, 1fr) 20px;
      gap: 12px;
      min-height: 64px;
      padding: 10px 14px;
    }

    &--list + &--list {
      border-top: 1px solid var(--color-border);
    }

    &--selected {
      background: color-mix(in srgb, var(--color-accent) 14%, transparent);
    }
  }

  &__bank-mark {
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    font-size: 13px;
    font-weight: 700;
    color: var(--color-on-primary);
    background: var(--color-accent);
    border-radius: var(--radius-card);
  }

  &__bank-copy {
    display: grid;
    min-width: 0;
  }

  &__bank-name {
    min-width: 0;
    font-size: 13px;
    font-weight: 600;
    line-height: 18px;
    overflow-wrap: anywhere;
  }

  &__check {
    justify-self: end;
    color: var(--color-success);
  }

  &__arrow {
    justify-self: end;
    color: var(--color-text-2);
  }

  &__empty {
    min-height: 240px;
    padding: 24px 0;
  }

  &__bank:focus-visible {
    z-index: 1;
    outline: 2px solid var(--color-primary);
    outline-offset: -2px;
  }

  &__bank:active {
    opacity: 0.78;
  }
}

.bank-selector__bank:disabled {
  cursor: wait;
}
</style>
