<script setup lang="ts">
import type { ActionSheetAction } from 'vant';

import type { DialCode } from '#/views/my/auth';

import { ref, toRef } from 'vue';
import { useI18n } from 'vue-i18n';
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router';

import { register } from '#/api/core';
import HeroImage from '#/assets/images/auth/hero-background.webp';
import Logo from '#/assets/images/logo/logo-alt.png';
import Locale from '#/components/locale/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { resolveRedirect } from '#/router/redirect';
import { useAuthStore } from '#/stores';
import { SUPPORTED_DIAL_CODES } from '#/views/my/auth';
import { isValidCustomerPassword } from '#/views/my/password';

import {
  initializeRegistrationDraft,
  registrationDraft,
  resetRegistrationDraft,
  retainRegistrationDraftForPrivacyPolicy,
} from './model';

type DialCodeAction = ActionSheetAction & { value: DialCode };

const route = useRoute();
const router = useRouter();
initializeRegistrationDraft(
  typeof route.query.inviteCode === 'string' ? route.query.inviteCode : '',
);
const form = registrationDraft.form;
const agreed = toRef(registrationDraft, 'agreed');
const dialCode = toRef(registrationDraft, 'dialCode');
const showDialCodes = ref(false);
const showPassword = ref(false);
const showConfirmation = ref(false);
const { t } = useI18n();
const auth = useAuthStore();
const submitting = ref(false);
const heroStyle = {
  backgroundImage: `linear-gradient(135deg, rgb(8 30 48 / 24%), rgb(8 30 48 / 86%)), url(${HeroImage})`,
};

onBeforeRouteLeave((to) => {
  if (to.name === 'privacy-policy') {
    retainRegistrationDraftForPrivacyPolicy();
  } else {
    resetRegistrationDraft();
  }
});

function selectDialCode(action: DialCodeAction) {
  dialCode.value = action.value;
  showDialCodes.value = false;
}

async function openLogin() {
  await router.push({
    path: '/login',
    query: route.query.redirect ? { redirect: route.query.redirect } : {},
  });
}

async function submit() {
  if (submitting.value) return;
  const requiredFields: Array<[boolean, string]> = [
    [!form.phone.trim(), t('registration.phoneRequired')],
    [!form.password, t('registration.passwordRequired')],
    [!form.confirmation, t('registration.confirmPasswordRequired')],
    [!form.inviteCode, t('registration.inviteCodeRequired')],
    [!agreed.value, t('registration.agreementRequired')],
  ];
  const missingField = requiredFields.find(([missing]) => missing);

  if (missingField) {
    showToast({ message: missingField[1], type: 'fail' });
    return;
  }
  if (form.confirmation !== form.password) {
    showToast({ message: t('registration.passwordMismatch'), type: 'fail' });
    return;
  }
  if (!/^(?!000000$)[0-9]{6}$/u.test(form.inviteCode)) {
    showToast({ message: t('registration.inviteCodeInvalid'), type: 'fail' });
    return;
  }
  if (!isValidCustomerPassword(form.password)) {
    showToast({ message: t('registration.passwordRule'), type: 'fail' });
    return;
  }
  submitting.value = true;
  try {
    await register({
      dialCode: dialCode.value,
      invitationCode: form.inviteCode,
      password: form.password,
      phone: form.phone,
    });
    const password = form.password;
    try {
      await auth.login({
        dialCode: dialCode.value,
        password,
        phone: form.phone,
      });
      form.password = '';
      form.confirmation = '';
      await router.replace(resolveRedirect(route.query.redirect));
    } catch {
      form.password = '';
      form.confirmation = '';
      await router.replace({
        path: '/login',
        query: {
          dialCode: dialCode.value,
          phone: form.phone,
          registration: 'succeeded',
          ...(route.query.redirect ? { redirect: route.query.redirect } : {}),
        },
      });
    }
  } catch {
    // The request interceptor presents the localized business error.
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <main class="mobile-page register-page">
    <section class="register-page__hero" :style="heroStyle">
      <NavBar
        class="register-page__nav"
        fixed
        left-arrow
        :border="false"
        :placeholder="false"
        :title="t('registration.title')"
      >
        <template #right>
          <Locale />
        </template>
      </NavBar>

      <div class="register-page__hero-content">
        <div class="register-page__brand">
          <span class="register-page__brand-mark">
            <img :src="Logo" :alt="t('home.title')" />
          </span>
          <div>
            <span class="register-page__brand-name">
              {{ t('home.title') }}
            </span>
            <h1 class="register-page__heading">
              {{ t('registration.heading') }}
            </h1>
          </div>
        </div>
      </div>
    </section>

    <section class="register-page__content">
      <div class="register-page__panel">
        <div
          class="register-page__mode"
          role="tablist"
          :aria-label="t('registration.title')"
        >
          <span
            class="register-page__mode-active"
            role="tab"
            aria-selected="true"
          >
            {{ t('registration.mode') }}
          </span>
          <van-icon
            class="register-page__mode-icon"
            name="shield-o"
            :aria-label="t('registration.mode')"
          />
        </div>

        <van-form class="register-page__form" @submit="submit">
          <div class="register-page__field-group">
            <label class="register-page__field-label" for="register-phone">
              {{ t('registration.phone') }}
            </label>
            <div class="register-page__phone-row">
              <button
                class="register-page__dial-code"
                type="button"
                :aria-label="t('registration.dialCode')"
                @click="showDialCodes = true"
              >
                <span>{{ dialCode }}</span>
                <van-icon name="arrow-down" aria-hidden="true" />
              </button>
              <van-field
                id="register-phone"
                v-model="form.phone"
                class="register-page__phone-field"
                autocomplete="tel-national"
                clearable
                name="phone"
                :placeholder="t('registration.phonePlaceholder')"
                type="tel"
              />
            </div>
          </div>

          <div class="register-page__field-group">
            <label class="register-page__field-label" for="register-password">
              {{ t('registration.password') }}
            </label>
            <van-field
              id="register-password"
              v-model="form.password"
              class="register-page__field"
              autocomplete="new-password"
              clearable
              name="password"
              :placeholder="t('registration.passwordPlaceholder')"
              :type="showPassword ? 'text' : 'password'"
            >
              <template #button>
                <van-icon
                  :name="showPassword ? 'eye-o' : 'closed-eye'"
                  role="button"
                  tabindex="0"
                  :aria-label="
                    showPassword
                      ? t('registration.hidePassword')
                      : t('registration.showPassword')
                  "
                  @click="showPassword = !showPassword"
                  @keydown.enter.prevent="showPassword = !showPassword"
                />
              </template>
            </van-field>
          </div>

          <div class="register-page__field-group">
            <label
              class="register-page__field-label"
              for="register-confirmation"
            >
              {{ t('registration.confirmPassword') }}
            </label>
            <van-field
              id="register-confirmation"
              v-model="form.confirmation"
              class="register-page__field"
              autocomplete="new-password"
              clearable
              name="confirmation"
              :placeholder="t('registration.confirmPasswordPlaceholder')"
              :type="showConfirmation ? 'text' : 'password'"
            >
              <template #button>
                <van-icon
                  :name="showConfirmation ? 'eye-o' : 'closed-eye'"
                  role="button"
                  tabindex="0"
                  :aria-label="
                    showConfirmation
                      ? t('registration.hidePassword')
                      : t('registration.showPassword')
                  "
                  @click="showConfirmation = !showConfirmation"
                  @keydown.enter.prevent="showConfirmation = !showConfirmation"
                />
              </template>
            </van-field>
          </div>

          <div class="register-page__field-group">
            <label class="register-page__field-label" for="register-invite">
              {{ t('registration.inviteCode') }}
            </label>
            <van-field
              id="register-invite"
              v-model="form.inviteCode"
              class="register-page__field"
              clearable
              inputmode="numeric"
              maxlength="6"
              name="inviteCode"
              :placeholder="t('registration.inviteCodePlaceholder')"
              type="digit"
            />
          </div>

          <van-checkbox
            v-model="agreed"
            class="register-page__check-row"
            icon-size="18px"
            :name="t('registration.agreement')"
          >
            {{ t('registration.agreement') }}
            <RouterLink
              class="register-page__policy"
              :to="{ name: 'privacy-policy' }"
              @click.stop
            >
              {{ t('registration.policy') }}
            </RouterLink>
          </van-checkbox>

          <div class="register-page__actions">
            <van-button
              class="register-page__primary"
              block
              :loading="submitting"
              :disabled="submitting"
              native-type="submit"
              type="primary"
            >
              {{ t('registration.submit') }}
            </van-button>
            <button
              class="register-page__text-action"
              type="button"
              @click="openLogin"
            >
              {{ t('registration.login') }}
            </button>
          </div>
        </van-form>
      </div>
    </section>
  </main>

  <van-action-sheet
    v-model:show="showDialCodes"
    :actions="SUPPORTED_DIAL_CODES.map((code) => ({ name: code, value: code }))"
    :title="t('registration.dialCode')"
    @select="selectDialCode"
  />
</template>

<style scoped lang="scss">
.register-page {
  --register-gutter: clamp(12px, 4vw, 20px);

  min-height: 100dvh;
  overflow: hidden;
  background: var(--color-canvas);

  @media (max-width: 359px) {
    --register-gutter: 12px;

    &__panel {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__hero {
      min-height: 218px;
    }
  }

  @media (min-width: 600px) {
    &__panel {
      padding-right: 24px;
      padding-left: 24px;
    }
  }

  &__hero {
    position: relative;
    min-height: 236px;
    overflow: hidden;
    background-color: var(--color-surface-deep);
    background-position: center;
    background-size: cover;
  }

  &__nav {
    --van-nav-bar-background: transparent;
    --van-nav-bar-icon-color: #fff;
    --van-nav-bar-text-color: #fff;
    --van-nav-bar-title-text-color: #fff;

    position: relative;
    z-index: 1;
  }

  &__hero-content {
    position: absolute;
    right: var(--register-gutter);
    bottom: 30px;
    left: var(--register-gutter);
    z-index: 1;
  }

  &__brand {
    display: flex;
    gap: 12px;
    align-items: center;
    width: min(100%, 390px);
    margin: 0 auto;
    color: #fff;
  }

  &__brand-mark {
    display: grid;
    flex: none;
    place-items: center;
    width: 50px;
    height: 50px;
    overflow: hidden;
    background: rgb(255 255 255 / 92%);
    border: 1px solid rgb(255 255 255 / 34%);
    border-radius: 14px;
    box-shadow: 0 10px 22px rgb(0 0 0 / 22%);

    img {
      width: 46px;
      height: 46px;
      object-fit: contain;
    }
  }

  &__brand-name {
    display: block;
    font-size: 11px;
    font-weight: 700;
    line-height: 1.2;
    text-transform: uppercase;
    letter-spacing: 0.08em;
    opacity: 0.76;
  }

  &__heading {
    max-width: 290px;
    margin: 4px 0 0;
    font-size: clamp(22px, 6vw, 30px);
    font-weight: 750;
    line-height: 1.15;
    letter-spacing: 0;
  }

  &__content {
    position: relative;
    z-index: 2;
    width: min(100%, 560px);
    padding: 0 var(--register-gutter) max(28px, env(safe-area-inset-bottom));
    margin: -16px auto 0;
  }

  &__panel {
    padding: 18px 14px 24px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 20px 20px 0 0;
    box-shadow: 0 -12px 32px rgb(0 0 0 / 14%);
  }

  &__mode {
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 44px;
    padding: 4px 6px 4px 4px;
    background: var(--color-surface-alt);
    border-radius: 12px;
  }

  &__mode-active {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    min-height: 36px;
    padding: 0 16px;
    font-size: 13px;
    font-weight: 700;
    color: #fff;
    background: var(--color-primary);
    border-radius: 9px;
    box-shadow: 0 5px 12px rgb(251 111 48 / 22%);
  }

  &__mode-icon {
    margin-right: 8px;
    font-size: 19px;
    color: var(--color-text-2);
  }

  &__form {
    display: grid;
    gap: 14px;
    margin-top: 20px;
  }

  &__field-group {
    display: grid;
    gap: 6px;
  }

  &__field-label {
    padding-left: 2px;
    font-size: 12px;
    font-weight: 650;
    line-height: 1.35;
    color: var(--color-text);
  }

  &__field,
  &__phone-row {
    min-height: 48px;
    background: var(--color-field);
    border: 1px solid transparent;
    border-radius: var(--radius-field);
    transition:
      border-color 160ms ease,
      box-shadow 160ms ease;
  }

  &__field {
    overflow: hidden;
    background: var(--color-field);
  }

  &__field:focus-within,
  &__phone-row:focus-within {
    border-color: var(--color-accent);
    box-shadow: 0 0 0 3px
      color-mix(in srgb, var(--color-accent) 18%, transparent);
  }

  &__phone-row {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    align-items: stretch;
    overflow: hidden;
  }

  &__dial-code {
    display: inline-flex;
    gap: 6px;
    align-items: center;
    min-width: 78px;
    min-height: 46px;
    padding: 0 10px 0 14px;
    font-size: 14px;
    color: var(--color-field-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-right: 1px solid rgb(13 15 53 / 12%);
  }

  &__dial-code:focus-visible,
  &__text-action:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }

  &__phone-field {
    border: 0;
    border-radius: 0;
    box-shadow: none;
  }

  &__check-row {
    display: flex;
    gap: 8px;
    align-items: flex-start;
    margin-top: 2px;
    font-size: 12px;
    line-height: 1.45;
    color: var(--color-text-2);
  }

  &__check-row :deep(.van-checkbox__label) {
    color: inherit;
  }

  &__policy {
    color: var(--color-primary);
  }

  &__actions {
    display: grid;
    gap: 10px;
    margin-top: 4px;
  }

  &__primary {
    height: 50px;
    font-size: 15px;
    font-weight: 700;
    border: 0;
    border-radius: var(--radius-button);
    box-shadow: 0 8px 18px rgb(251 111 48 / 22%);
  }

  &__text-action {
    min-height: 44px;
    padding: 8px 0;
    font-size: 16px;
    font-weight: 700;
    line-height: 1.5;
    color: var(--color-text);
    text-align: center;
    text-decoration: none;
    text-underline-offset: 4px;
    cursor: pointer;
    background: transparent;
    border: 0;

    &:hover,
    &:active {
      text-decoration: underline;
    }
  }

  :deep(.van-cell) {
    min-height: 46px;
    padding: 0 12px;
    background: var(--color-field);
  }

  :deep(.van-field__body),
  :deep(.van-field__control) {
    min-height: 46px;
  }

  :deep(.van-field__control) {
    font-size: 14px;
    color: var(--color-field-text);
  }

  :deep(.van-field__control::placeholder) {
    color: var(--color-field-muted);
    opacity: 1;
  }

  :deep(.van-field__button) {
    padding-left: 6px;
  }
}
</style>
