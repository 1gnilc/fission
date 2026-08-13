<script setup lang="ts">
import { computed, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import NavBar from '#/components/nav-bar/index.vue';

import { bankAccountDraft, bankOptions } from './model';

const { t } = useI18n();
const router = useRouter();
const query = ref('');
const filteredBanks = computed(() => {
  const normalizedQuery = query.value.trim().toLocaleLowerCase();

  if (!normalizedQuery) return bankOptions;

  return bankOptions.filter(
    ({ code, name }) =>
      code.toLocaleLowerCase().includes(normalizedQuery) ||
      name.toLocaleLowerCase().includes(normalizedQuery),
  );
});

function selectBank(bankCode: string) {
  bankAccountDraft.bankCode = bankCode;
  router.back();
}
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

        <div v-if="filteredBanks.length" class="bank-account-options__list">
          <button
            v-for="bank in filteredBanks"
            :key="bank.code"
            class="bank-account-options__bank bank-account-options__bank--list"
            :class="{
              'bank-account-options__bank--selected':
                bank.code === bankAccountDraft.bankCode,
            }"
            type="button"
            @click="selectBank(bank.code)"
          >
            <span class="bank-account-options__bank-mark" aria-hidden="true">
              {{ bank.name.slice(0, 1) }}
            </span>
            <span class="bank-account-options__bank-copy">
              <strong class="bank-account-options__bank-name">
                {{ bank.name }}
              </strong>
              <span class="bank-account-options__bank-code">
                {{ t('bankAccount.bankCode', { code: bank.code }) }}
              </span>
            </span>
            <van-icon
              v-if="bank.code === bankAccountDraft.bankCode"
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

        <van-empty
          v-else
          class="bank-account-options__empty"
          :description="t('bankAccount.noBanks')"
          image="search"
        />
      </section>
    </div>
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

  &__bank-name,
  &__bank-code {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  &__bank-name {
    font-size: 13px;
    font-weight: 600;
    line-height: 18px;
  }

  &__bank-code {
    margin-top: 2px;
    font-size: 11px;
    line-height: 16px;
    color: var(--color-text-2);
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
