<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import NavBar from '#/components/nav-bar/index.vue';

import { bankAccountDraft, bankOptions, saveBankAccountDraft } from './model';

const { t } = useI18n();
const router = useRouter();
const paymentPassword = ref('');
const showPaymentKeyboard = ref(false);
const showPaymentPasswordDialog = ref(false);
const selectedBank = computed(() =>
  bankOptions.find(({ code }) => code === bankAccountDraft.bankCode),
);
const title = computed(() =>
  t(
    bankAccountDraft.mode === 'edit'
      ? 'bankAccount.editTitle'
      : 'bankAccount.addTitle',
  ),
);
const canSubmit = computed(
  () =>
    bankAccountDraft.holder.trim().length > 0 &&
    bankAccountDraft.accountNumber.trim().length > 0 &&
    bankAccountDraft.bankCode.length > 0,
);

function selectBank() {
  void router.push({ name: 'bank-account-options' });
}

function requestPaymentPassword() {
  if (!canSubmit.value) return;

  paymentPassword.value = '';
  showPaymentPasswordDialog.value = true;
  showPaymentKeyboard.value = true;
}

function cancelPaymentPassword() {
  paymentPassword.value = '';
  showPaymentKeyboard.value = false;
  showPaymentPasswordDialog.value = false;
}

function saveVerifiedAccount() {
  if (paymentPassword.value.length !== 6) return;

  paymentPassword.value = '';
  showPaymentKeyboard.value = false;
  showPaymentPasswordDialog.value = false;
  saveBankAccountDraft();
  showToast(t('bankAccount.saved'));
  void router.replace({ name: 'bank-account' });
}

watch(paymentPassword, (value) => {
  if (showPaymentPasswordDialog.value && value.length === 6) {
    saveVerifiedAccount();
  }
});
</script>

<template>
  <main class="mobile-page bank-account-page bank-account-edit">
    <NavBar left-arrow :title="title" />

    <div class="mobile-page__content bank-account-edit__content">
      <form
        class="bank-account-edit__form"
        @submit.prevent="requestPaymentPassword"
      >
        <div class="bank-account-edit__settings">
          <van-field
            v-model="bankAccountDraft.holder"
            class="bank-account-edit__setting"
            autocomplete="name"
            clearable
            :label="t('bankAccount.holder')"
            name="holder"
            :placeholder="t('bankAccount.holderPlaceholder')"
          >
            <template #left-icon>
              <van-icon name="contact-o" aria-hidden="true" />
            </template>
          </van-field>

          <van-field
            v-model="bankAccountDraft.accountNumber"
            class="bank-account-edit__setting"
            autocomplete="off"
            clearable
            :label="t('bankAccount.accountNumber')"
            name="accountNumber"
            :placeholder="t('bankAccount.accountNumberPlaceholder')"
          >
            <template #left-icon>
              <van-icon name="credit-pay" aria-hidden="true" />
            </template>
          </van-field>

          <button
            class="bank-account-edit__setting bank-account-edit__bank"
            type="button"
            @click="selectBank"
          >
            <span class="bank-account-edit__setting-icon" aria-hidden="true">
              <van-icon name="balance-o" />
            </span>
            <span class="bank-account-edit__setting-label">
              {{ t('bankAccount.bank') }}
            </span>
            <span
              class="bank-account-edit__setting-value"
              :class="{
                'bank-account-edit__setting-value--placeholder': !selectedBank,
              }"
            >
              {{ selectedBank?.name ?? t('bankAccount.selectBank') }}
            </span>
            <van-icon
              class="bank-account-edit__setting-arrow"
              name="arrow"
              aria-hidden="true"
            />
          </button>
        </div>

        <van-button
          block
          class="bank-account-edit__submit"
          :disabled="!canSubmit"
          native-type="submit"
          type="primary"
        >
          {{ t('bankAccount.save') }}
        </van-button>
      </form>
    </div>

    <van-dialog
      v-model:show="showPaymentPasswordDialog"
      class="bank-account-edit__verification-dialog"
      :cancel-button-text="t('bankAccount.cancel')"
      show-cancel-button
      :show-confirm-button="false"
      :title="t('bankAccount.verifyPaymentPassword')"
      @cancel="cancelPaymentPassword"
    >
      <div class="bank-account-edit__verification">
        <p class="bank-account-edit__verification-copy">
          {{ t('bankAccount.paymentPasswordPrompt') }}
        </p>
        <div
          class="bank-account-edit__pin-control"
          role="button"
          tabindex="0"
          :aria-label="`${t('bankAccount.paymentPassword')} ${paymentPassword.length}/6`"
          @click="showPaymentKeyboard = true"
          @keydown.enter.prevent="showPaymentKeyboard = true"
          @keydown.space.prevent="showPaymentKeyboard = true"
        >
          <van-password-input
            class="bank-account-edit__pin"
            :focused="showPaymentKeyboard"
            :value="paymentPassword"
            @focus="showPaymentKeyboard = true"
          />
        </div>
      </div>
    </van-dialog>

    <van-number-keyboard
      v-model="paymentPassword"
      class="bank-account-edit__keyboard"
      :maxlength="6"
      :show="showPaymentPasswordDialog && showPaymentKeyboard"
      :title="t('bankAccount.paymentPassword')"
      :z-index="2100"
      @blur="showPaymentKeyboard = false"
    />
  </main>
</template>

<style scoped lang="scss">
.bank-account-edit {
  &__content,
  &__form {
    display: grid;
    gap: 20px;
  }

  &__settings {
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  :deep(.van-field.bank-account-edit__setting) {
    display: grid;
    grid-template:
      'icon label' auto
      'value value' minmax(24px, auto) / 24px minmax(0, 1fr);
    gap: 6px 8px;
    min-height: 82px;
    padding: 15px 16px;
    background: var(--color-surface);
  }

  :deep(.van-field.bank-account-edit__setting + .van-field) {
    border-top: 1px solid var(--color-border);
  }

  :deep(.van-field__label) {
    display: flex;
    grid-area: label;
    align-items: center;
    justify-content: flex-start;
    width: auto;
    margin: 0;
    font-size: 13px;
    font-weight: 600;
    line-height: 19px;
    color: var(--color-text);
    text-align: left;
  }

  :deep(.van-field__left-icon) {
    display: inline-grid;
    grid-area: icon;
    place-items: center;
    width: 24px;
    margin: 0;
    font-size: 19px;
    color: var(--color-primary);
  }

  :deep(.van-field__value) {
    grid-area: value;
    align-self: center;
    min-width: 0;
  }

  :deep(.van-field__body),
  :deep(.van-field__control) {
    min-width: 0;
  }

  :deep(.van-field__control) {
    font-size: 14px;
    color: var(--color-text);
  }

  :deep(.van-field__control::placeholder) {
    color: var(--color-text-2);
  }

  &__bank {
    display: grid;
    grid-template:
      'icon label arrow' auto
      'value value arrow' minmax(24px, auto) / 24px minmax(0, 1fr) 20px;
    gap: 6px 8px;
    align-items: center;
    width: 100%;
    min-height: 82px;
    padding: 15px 16px;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: transparent;
    border: 0;
    border-top: 1px solid var(--color-border);
  }

  &__setting-icon {
    display: grid;
    grid-area: icon;
    place-items: center;
    font-size: 19px;
    color: var(--color-primary);
  }

  &__setting-label {
    grid-area: label;
    font-size: 13px;
    font-weight: 600;
    line-height: 19px;
  }

  &__setting-value {
    grid-area: value;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    line-height: 20px;
    white-space: nowrap;

    &--placeholder {
      color: var(--color-text-2);
    }
  }

  &__setting-arrow {
    grid-area: arrow;
    justify-self: end;
    color: var(--color-text-2);
  }

  &__submit {
    min-height: 48px;
    font-weight: 650;
    border-radius: 8px;
  }

  &__verification {
    padding: 14px 16px 20px;
  }

  &__verification-copy {
    margin: 0 0 16px;
    font-size: 13px;
    line-height: 20px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__pin-control {
    border-radius: 8px;
  }

  :deep(.van-password-input.bank-account-edit__pin) {
    margin: 0;
  }

  :deep(.bank-account-edit__pin .van-password-input__security) {
    overflow: hidden;
    border-radius: 8px;
  }

  &__bank:focus-visible,
  &__pin-control:focus-visible {
    outline: 2px solid var(--color-primary);
    outline-offset: -2px;
  }
}

:global(.bank-account-edit__verification-dialog) {
  --van-dialog-radius: 8px;
  --van-dialog-width: min(360px, calc(100vw - 32px));

  top: auto;
  bottom: calc(348px + env(safe-area-inset-bottom));
  transform: none;
}

:global(.van-number-keyboard.bank-account-edit__keyboard) {
  right: 0;
  width: min(100%, var(--mobile-page-width));
  margin: 0 auto;
}

@media (max-width: 359px) {
  .bank-account-edit {
    :deep(.van-field.bank-account-edit__setting) {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__bank {
      padding-right: 12px;
      padding-left: 12px;
    }
  }
}
</style>
