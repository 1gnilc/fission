<script setup lang="ts">
import type { FinanceApi } from '#/api/core/finance';

import { onMounted, onUnmounted, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { getPaymentBankPage } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

import { binding } from './binding';

const bankOptions = ref<FinanceApi.PaymentBank[]>([]);

/** 银行选择列表加载方式：替换、刷新或追加。 */
type LoadMode = 'append' | 'refresh' | 'replace';

const { t } = useI18n();
const router = useRouter();
const query = ref('');
const error = ref(false);
const loading = ref(false);
const loadMoreError = ref(false);
const loadingMore = ref(false);
const refreshing = ref(false);
const PAGE_SIZE = 30;
const SEARCH_DEBOUNCE_MS = 300;
const currentPage = ref(1);
const finished = ref(false);
let requestSequence = 0;
let requestController: AbortController | undefined;
let searchTimer: ReturnType<typeof setTimeout> | undefined;

function selectBank(bank: FinanceApi.PaymentBank) {
  binding.formValues.paymentBank = bank;
  router.back();
}

function clearSearchTimer() {
  if (searchTimer !== undefined) {
    clearTimeout(searchTimer);
    searchTimer = undefined;
  }
}

/** 取消用于终止旧请求，世代递增同时防止已经到达或不响应取消的旧结果回写。 */
function abortActiveRequest() {
  if (requestController) {
    requestSequence++;
    requestController.abort();
    requestController = undefined;
  }
}

/** 搜索和刷新替换首页，追加失败保留已有银行；只允许当前请求更新结果、错误与 loading。 */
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
    if (replace) bankOptions.value = page.list;
    else bankOptions.value.push(...page.list);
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
  bankOptions.value = [];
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
  <main class="mobile-page bank-account-page bank-account-options">
    <NavBar left-arrow :title="t('bankAccount.selectBankTitle')" />

    <div class="bank-account-options__search-wrap">
      <van-search
        v-model="query"
        class="bank-account-options__search"
        clearable
        :placeholder="t('bankAccount.searchBank')"
        shape="round"
      />
    </div>

    <van-pull-refresh v-model="refreshing" @refresh="loadBanks('refresh')">
      <div class="mobile-page__content bank-account-options__content">
        <section
          class="bank-account-options__section"
          aria-labelledby="all-bank-title"
        >
          <h1 id="all-bank-title" class="bank-account-options__title">
            {{
              query.trim()
                ? t('bankAccount.searchResults')
                : t('bankAccount.allBanks')
            }}
          </h1>

          <van-loading v-if="loading && !bankOptions.length" />
          <van-button
            v-else-if="error && !bankOptions.length"
            icon="replay"
            size="small"
            @click="loadBanks('replace')"
          >
            {{ t('bankAccount.retry') }}
          </van-button>
          <van-notice-bar
            v-else-if="error"
            left-icon="warning-o"
            :text="t('bankAccount.loadFailed')"
            wrapable
          />
          <van-list
            v-if="bankOptions.length"
            v-model:error="loadMoreError"
            v-model:loading="loadingMore"
            :error-text="t('bankAccount.loadFailed')"
            :finished="finished"
            :finished-text="t('bankAccount.noMore')"
            :immediate-check="false"
            @load="loadMore"
          >
            <div class="bank-account-options__list">
              <button
                v-for="bank in bankOptions"
                :key="bank.id"
                class="bank-account-options__bank bank-account-options__bank--list"
                :class="{
                  'bank-account-options__bank--selected':
                    bank.id === binding.formValues.paymentBank?.id,
                }"
                type="button"
                @click="selectBank(bank)"
              >
                <span
                  class="bank-account-options__bank-mark"
                  aria-hidden="true"
                >
                  {{ bank.name.slice(0, 1) }}
                </span>
                <span class="bank-account-options__bank-copy">
                  <strong class="bank-account-options__bank-name">
                    {{ bank.name }}
                  </strong>
                </span>
                <van-icon
                  v-if="bank.id === binding.formValues.paymentBank?.id"
                  class="bank-account-options__check"
                  name="success"
                  aria-hidden="true"
                />
                <van-icon
                  v-else
                  class="bank-account-options__arrow"
                  name="arrow"
                  aria-hidden="true"
                />
              </button>
            </div>
          </van-list>

          <van-empty
            v-else-if="!loading && !error"
            class="bank-account-options__empty"
            :description="t('bankAccount.noBanks')"
            image="search"
          />
        </section>
      </div>
    </van-pull-refresh>
  </main>
</template>

<style scoped lang="scss">
.bank-account-options {
  &__search-wrap {
    position: sticky;
    top: var(--van-nav-bar-height);
    z-index: 2;
    padding: 10px 16px;
    background: var(--color-nav);
    border-top: 1px solid var(--color-border);
  }

  :deep(.van-search.bank-account-options__search) {
    padding: 0;
    background: transparent;
  }

  :deep(.van-search__content) {
    min-height: 42px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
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
    padding-top: 20px;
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
    border-radius: 8px;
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
    border-radius: 8px;
  }

  &__bank-copy {
    display: grid;
    min-width: 0;
  }

  &__bank-name {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 13px;
    font-weight: 600;
    line-height: 18px;
    white-space: nowrap;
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
</style>
