<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import { CONTACT_PHONE_LENGTHS, isValidContactPhone } from '@vben/utils/shared';

import axios from 'axios';

import { bindWithdrawalAccount } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';

import BankSelector from './bank-selector.vue';
import { bankAccountDraft, bankOptions, resetBankAccountDraft } from './model';

const { t } = useI18n();
const router = useRouter();
const route = useRoute();
const auth = useAuthStore();
const showBankSelector = computed({
  get: () => route.query.bank === 'select',
  set: (show: boolean) => {
    if (show) {
      void router.push({ query: { ...route.query, bank: 'select' } });
      return;
    }
    const previous = router.options.history.state.back;
    if (
      typeof previous === 'string' &&
      router.resolve(previous).path === route.path &&
      router.resolve(previous).query.bank !== 'select'
    ) {
      router.back();
    } else {
      const query = { ...route.query };
      delete query.bank;
      void router.replace({ query });
    }
  },
});
const paymentPassword = ref('');
const submitting = ref(false);
const showPaymentKeyboard = ref(false);
const showDialCodes = ref(false);
const dialCodeActions = Object.keys(CONTACT_PHONE_LENGTHS).map((value) => ({
  name: `+${value}`,
  value,
}));
const showPaymentPasswordDialog = ref(false);
const selectedBank = computed(() =>
  bankOptions.find(({ id }) => id === bankAccountDraft.paymentBankId),
);
const phoneError = computed(() => {
  const { dialCode, phone } = bankAccountDraft;
  if (!phone || isValidContactPhone(dialCode, phone)) return '';
  if (dialCode === '234' && /^0[0-9]{10}$/.test(phone)) {
    return t('bankAccount.phoneRemoveLeadingZero');
  }
  return t('bankAccount.phonePlaceholder', {
    length: CONTACT_PHONE_LENGTHS[dialCode],
  });
});
const canSubmit = computed(
  () =>
    bankAccountDraft.accountHolder.trim().length > 0 &&
    bankAccountDraft.accountNumber.trim().length > 0 &&
    bankAccountDraft.paymentBankId.length > 0 &&
    isValidContactPhone(bankAccountDraft.dialCode, bankAccountDraft.phone),
);

function selectDialCode(action: (typeof dialCodeActions)[number]) {
  bankAccountDraft.dialCode = action.value;
  showDialCodes.value = false;
}

function selectBank() {
  showBankSelector.value = true;
}

async function requestPaymentPassword() {
  if (!canSubmit.value) return;
  if (auth.userInfo?.paymentPasswordSet === false) {
    showToast({ message: t('bankAccount.setPaymentPassword'), type: 'fail' });
    await router.push({ name: 'security-payment-password' });
    return;
  }
  paymentPassword.value = '';
  showPaymentPasswordDialog.value = true;
  showPaymentKeyboard.value = true;
}

function cancelPaymentPassword() {
  paymentPassword.value = '';
  showPaymentKeyboard.value = false;
  showPaymentPasswordDialog.value = false;
}

async function returnToAccountList() {
  const previousPath = router.options.history.state.back;
  if (
    typeof previousPath === 'string' &&
    router.resolve(previousPath).name === 'bank-account'
  ) {
    router.back();
    return;
  }
  await router.replace({ name: 'bank-account' });
}

async function saveVerifiedAccount() {
  if (paymentPassword.value.length !== 6 || submitting.value) return;

  submitting.value = true;
  showPaymentKeyboard.value = false;
  const secret = paymentPassword.value;
  try {
    const data = {
      accountHolder: bankAccountDraft.accountHolder
        .trim()
        .replaceAll(/\s+/gu, ' '),
      accountNumber: bankAccountDraft.accountNumber
        .replaceAll(/\s/gu, '')
        .replaceAll(/[a-z]/g, (value) => value.toUpperCase()),
      dialCode: bankAccountDraft.dialCode,
      phone: bankAccountDraft.phone,
      paymentPassword: secret,
      paymentBankId: bankAccountDraft.paymentBankId,
    };
    await bindWithdrawalAccount(data);
    showToast({ message: t('bankAccount.saved'), type: 'success' });
    resetBankAccountDraft();
    await returnToAccountList();
  } catch (error: unknown) {
    if (axios.isAxiosError(error) && !error.response) {
      await returnToAccountList();
    } else {
      await auth.getUserInfo().catch(() => undefined);
      if (auth.userInfo?.paymentPasswordSet === false) {
        showToast({
          message: t('bankAccount.setPaymentPassword'),
          type: 'fail',
        });
        await router.push({ name: 'security-payment-password' });
      }
    }
  } finally {
    paymentPassword.value = '';
    showPaymentPasswordDialog.value = false;
    submitting.value = false;
  }
}

watch(paymentPassword, (value) => {
  if (showPaymentPasswordDialog.value && value.length === 6) {
    void saveVerifiedAccount();
  }
});
</script>

<template>
  <main class="mobile-page bank-account-page bank-account-bind">
    <NavBar left-arrow :title="t('bankAccount.addTitle')" />

    <div class="mobile-page__content bank-account-bind__content">
      <form
        class="bank-account-bind__form"
        @submit.prevent="requestPaymentPassword()"
      >
        <div class="bank-account-bind__settings">
          <van-field
            v-model="bankAccountDraft.accountHolder"
            class="bank-account-bind__setting"
            autocomplete="name"
            clearable
            :label="t('bankAccount.accountHolder')"
            name="accountHolder"
            :placeholder="t('bankAccount.accountHolderPlaceholder')"
          >
            <template #left-icon>
              <van-icon name="contact-o" aria-hidden="true" />
            </template>
          </van-field>

          <van-field
            v-model="bankAccountDraft.accountNumber"
            class="bank-account-bind__setting"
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

          <div
            class="bank-account-bind__setting bank-account-bind__phone-setting"
          >
            <label
              class="bank-account-bind__phone-label"
              for="bank-account-phone"
            >
              <span class="bank-account-bind__setting-icon" aria-hidden="true">
                <van-icon name="phone-o" />
              </span>
              <span class="bank-account-bind__setting-label">{{
                t('bankAccount.phone')
              }}</span>
            </label>
            <div class="bank-account-bind__phone-row">
              <button
                class="bank-account-bind__dial-code"
                type="button"
                :aria-label="t('bankAccount.dialCode')"
                @click="showDialCodes = true"
              >
                <span>+{{ bankAccountDraft.dialCode }}</span>
                <van-icon name="arrow-down" aria-hidden="true" />
              </button>
              <van-field
                id="bank-account-phone"
                v-model="bankAccountDraft.phone"
                class="bank-account-bind__phone-field"
                autocomplete="tel-national"
                type="tel"
                clearable
                name="phone"
                :placeholder="
                  t('bankAccount.phonePlaceholder', {
                    length: CONTACT_PHONE_LENGTHS[bankAccountDraft.dialCode],
                  })
                "
              />
            </div>
            <p
              v-if="phoneError"
              class="bank-account-bind__phone-error"
              role="alert"
            >
              {{ phoneError }}
            </p>
          </div>

          <button
            class="bank-account-bind__setting bank-account-bind__bank"
            type="button"
            @click="selectBank"
          >
            <span class="bank-account-bind__setting-icon" aria-hidden="true">
              <van-icon name="balance-o" />
            </span>
            <span class="bank-account-bind__setting-label">
              {{ t('bankAccount.bank') }}
            </span>
            <span
              class="bank-account-bind__setting-value"
              :class="{
                'bank-account-bind__setting-value--placeholder': !selectedBank,
              }"
            >
              {{ selectedBank?.name ?? t('bankAccount.selectBank') }}
            </span>
            <van-icon
              class="bank-account-bind__setting-arrow"
              name="arrow"
              aria-hidden="true"
            />
          </button>
        </div>

        <van-button
          block
          class="bank-account-bind__submit"
          :disabled="!canSubmit"
          native-type="submit"
          type="primary"
          :loading="submitting"
        >
          {{ t('bankAccount.save') }}
        </van-button>
      </form>
    </div>

    <van-action-sheet
      v-model:show="showDialCodes"
      :actions="dialCodeActions"
      :title="t('bankAccount.dialCode')"
      @select="selectDialCode"
    />

    <van-dialog
      v-model:show="showPaymentPasswordDialog"
      class="bank-account-bind__verification-dialog"
      :cancel-button-text="t('bankAccount.cancel')"
      show-cancel-button
      :show-confirm-button="false"
      :title="t('bankAccount.verifyPaymentPassword')"
      @cancel="cancelPaymentPassword"
    >
      <div class="bank-account-bind__verification">
        <p class="bank-account-bind__verification-copy">
          {{ t('bankAccount.paymentPasswordPrompt') }}
        </p>
        <div
          class="bank-account-bind__pin-control"
          role="button"
          tabindex="0"
          :aria-label="`${t('bankAccount.paymentPassword')} ${paymentPassword.length}/6`"
          @click="showPaymentKeyboard = true"
          @keydown.enter.prevent="showPaymentKeyboard = true"
          @keydown.space.prevent="showPaymentKeyboard = true"
        >
          <van-password-input
            :gutter="6"
            class="bank-account-bind__pin"
            :focused="showPaymentKeyboard"
            :value="paymentPassword"
            @focus="showPaymentKeyboard = true"
          />
        </div>
      </div>
    </van-dialog>

    <van-number-keyboard
      v-model="paymentPassword"
      class="bank-account-bind__keyboard"
      :maxlength="6"
      :show="showPaymentPasswordDialog && showPaymentKeyboard"
      :title="t('bankAccount.paymentPassword')"
      :z-index="2100"
      @blur="showPaymentKeyboard = false"
    />
  </main>
  <van-popup
    v-model:show="showBankSelector"
    class="bank-account-bind__selector"
    position="bottom"
    round
    :close-on-popstate="false"
    safe-area-inset-bottom
  >
    <BankSelector v-if="showBankSelector" @close="showBankSelector = false" />
  </van-popup>
</template>

<style scoped lang="scss">
.bank-account-bind {
  &__content,
  &__form {
    display: grid;
    gap: 20px;
  }

  &__settings {
    padding: 4px 0;
    overflow: hidden;
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
  }

  :deep(.van-field.bank-account-bind__setting) {
    display: grid;
    grid-template:
      'icon label' auto
      'value value' minmax(24px, auto) / 24px minmax(0, 1fr);
    gap: 6px 8px;
    min-height: 82px;
    padding: 15px 16px;
    background: var(--color-surface);
  }

  :deep(.van-field.bank-account-bind__setting + .van-field) {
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

  &__phone-setting {
    padding: 15px 16px;
    border-top: 1px solid var(--color-border);
  }

  &__phone-label {
    display: grid;
    grid-template: 'icon label' auto / 24px minmax(0, 1fr);
    gap: 8px;
    align-items: center;
    margin-bottom: 6px;
  }

  &__phone-error {
    margin: 6px 0 0;
    font-size: 12px;
    line-height: 18px;
    color: var(--van-field-error-message-color);
  }

  &__phone-row {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    align-items: stretch;
  }

  &__dial-code {
    display: inline-flex;
    gap: 6px;
    align-items: center;
    min-height: 36px;
    padding: 0 12px 0 0;
    font-size: 14px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-right: 1px solid var(--color-border);
  }

  :deep(.van-field.bank-account-bind__phone-field) {
    min-width: 0;
    padding: 6px 0 6px 12px;
    background: transparent;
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
    border-radius: var(--radius-card);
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
    border-radius: var(--radius-card);
  }

  :deep(.van-password-input.bank-account-bind__pin) {
    margin: 0;
  }

  :deep(.bank-account-bind__pin .van-password-input__security) {
    overflow: visible;
  }

  :deep(.bank-account-bind__pin .van-password-input__security li) {
    border: 1px solid var(--color-border);
    border-radius: 6px;
  }

  &__dial-code:focus-visible,
  &__bank:focus-visible,
  &__pin-control:focus-visible {
    outline: 2px solid var(--color-primary);
    outline-offset: -2px;
  }
}

:global(.bank-account-bind__verification-dialog) {
  --van-dialog-radius: 8px;
  --van-dialog-width: min(360px, calc(100vw - 32px));

  top: auto;
  bottom: calc(348px + env(safe-area-inset-bottom));
  transform: none;
}

:global(.van-number-keyboard.bank-account-bind__keyboard) {
  right: 0;
  width: min(100%, var(--mobile-page-width));
  margin: 0 auto;
}

@media (max-width: 359px) {
  .bank-account-bind {
    :deep(.van-field.bank-account-bind__setting) {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__bank,
    &__phone-setting {
      padding-right: 12px;
      padding-left: 12px;
    }
  }
}

.bank-account-bind__selector {
  height: 88dvh;
  max-height: 88dvh;
}
</style>
