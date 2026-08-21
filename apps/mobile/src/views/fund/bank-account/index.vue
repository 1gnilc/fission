<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { getWithdrawalAccount } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

import {
  bankOptions,
  replaceSavedBankAccount,
  resetBankAccountDraft,
  savedBankAccount,
} from './model';

const { t } = useI18n();
const router = useRouter();
const error = ref(false);
const loading = ref(false);
const refreshing = ref(false);

function getBankName() {
  return (
    savedBankAccount.value?.bankName ??
    bankOptions.find(({ id }) => id === savedBankAccount.value?.paymentBankId)
      ?.name ??
    savedBankAccount.value?.paymentBankId
  );
}

async function loadAccount(refresh = false) {
  if (loading.value) return;
  loading.value = true;
  refreshing.value = refresh;
  error.value = false;
  try {
    replaceSavedBankAccount(await getWithdrawalAccount());
  } catch {
    error.value = true;
  } finally {
    loading.value = false;
    refreshing.value = false;
  }
}

function addAccount() {
  resetBankAccountDraft();
  void router.push({ name: 'bank-account-bind' });
}

function requestAccountChange() {
  showToast({ message: t('bankAccount.changeContactManager') });
}

onMounted(() => void loadAccount());
</script>

<template>
  <main class="mobile-page bank-account-page bank-account-view">
    <NavBar left-arrow :title="t('bankAccount.title')">
      <template #right>
        <button
          v-if="!savedBankAccount"
          class="bank-account-view__add"
          type="button"
          :aria-label="t('bankAccount.add')"
          @click="addAccount"
        >
          <van-icon name="plus" aria-hidden="true" />
        </button>
      </template>
    </NavBar>

    <van-pull-refresh v-model="refreshing" @refresh="loadAccount(true)">
      <div class="mobile-page__content bank-account-view__content">
        <div class="bank-account-view__heading">
          <h1 class="bank-account-view__title">
            {{ t('bankAccount.savedAccount') }}
          </h1>
        </div>

        <van-notice-bar
          v-if="error && savedBankAccount"
          left-icon="warning-o"
          :text="t('bankAccount.loadFailed')"
          wrapable
        />

        <template v-if="savedBankAccount">
          <section
            class="bank-account-view__account-container"
            :aria-label="t('bankAccount.savedAccount')"
          >
            <button
              class="bank-account-view__account"
              type="button"
              :aria-label="t('bankAccount.change')"
              @click="requestAccountChange"
            >
              <span class="bank-account-view__account-header">
                <span class="bank-account-view__bank-icon" aria-hidden="true">
                  <van-icon name="balance-o" />
                </span>
                <span class="bank-account-view__bank-copy">
                  <strong class="bank-account-view__bank-name">
                    {{ getBankName() }}
                  </strong>
                  <span class="bank-account-view__bank-code">
                    {{
                      t('bankAccount.bankCode', {
                        code: savedBankAccount.bankCode,
                      })
                    }}
                  </span>
                </span>
                <span class="bank-account-view__change">
                  {{ t('bankAccount.change') }}
                </span>
              </span>

              <span class="bank-account-view__account-number">
                {{ savedBankAccount.accountNumber }}
              </span>

              <span class="bank-account-view__account-holder">
                <span>{{ t('bankAccount.accountHolder') }}</span>
                <strong>{{ savedBankAccount.accountHolder }}</strong>
              </span>
            </button>
          </section>
        </template>
        <van-loading v-else-if="loading" />
        <van-button
          v-else-if="error"
          icon="replay"
          size="small"
          @click="loadAccount()"
        >
          {{ t('bankAccount.retry') }}
        </van-button>
        <van-empty v-else :description="t('bankAccount.empty')" />
      </div>
    </van-pull-refresh>
  </main>
</template>

<style scoped lang="scss">
.bank-account-view {
  &__add {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    margin-right: calc(0px - var(--van-padding-md));
    font-size: 23px;
    color: var(--van-nav-bar-icon-color);
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__content {
    display: grid;
    gap: 14px;
  }

  &__heading {
    display: flex;
    gap: 12px;
    align-items: baseline;
    justify-content: space-between;
  }

  &__title {
    margin: 0;
    font-size: 17px;
    font-weight: 650;
    line-height: 24px;
    letter-spacing: 0;
  }

  &__account-container {
    display: grid;
    gap: 12px;
  }

  &__account {
    display: grid;
    gap: 10px;
    width: 100%;
    min-height: 140px;
    padding: 14px 16px;
    overflow: hidden;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
    box-shadow: 0 10px 26px rgb(13 15 53 / 18%);
  }

  &__account-header {
    display: grid;
    grid-template-columns: 36px minmax(0, 1fr) max-content;
    gap: 10px;
    align-items: center;
  }

  &__bank-icon {
    display: grid;
    place-items: center;
    width: 36px;
    height: 36px;
    font-size: 19px;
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
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  &__bank-name {
    font-size: 15px;
    line-height: 21px;
  }

  &__bank-code {
    margin-top: 2px;
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);
  }

  &__change {
    justify-self: end;
    font-size: 13px;
    color: var(--color-text-2);
    white-space: nowrap;
  }

  &__account-number {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 20px;
    font-weight: 650;
    font-variant-numeric: tabular-nums;
    line-height: 26px;
    white-space: nowrap;
  }

  &__account-holder {
    display: grid;
    gap: 0;
    min-width: 0;
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);

    strong {
      min-width: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 14px;
      font-weight: 600;
      color: var(--color-text);
      white-space: nowrap;
    }
  }

  &__add:focus-visible,
  &__account:focus-visible {
    outline: 2px solid var(--color-primary);
    outline-offset: 2px;
  }

  &__add:active,
  &__account:active {
    opacity: 0.78;
  }
}

@media (max-width: 359px) {
  .bank-account-view {
    &__account {
      min-height: 136px;
      padding-right: 14px;
      padding-left: 14px;
    }

    &__account-number {
      font-size: 18px;
    }
  }
}
</style>
