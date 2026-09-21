<script setup lang="ts">
import type { ActionSheetAction } from 'vant';

import type { DialCode } from '#/views/my/auth';

import { onMounted, reactive, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import Locale from '#/components/locale/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { resolveRedirect } from '#/router/redirect';
import { useAuthStore } from '#/stores';
import { SUPPORTED_DIAL_CODES } from '#/views/my/auth';

type DialCodeAction = ActionSheetAction & { value: DialCode };

interface LoginForm {
  password: string;
  phone: string;
}

const form = reactive<LoginForm>({ password: '', phone: '' });
const route = useRoute();
const router = useRouter();
const showDialCodes = ref(false);
const dialCode = ref<DialCode>('+234');
const showPassword = ref(false);
const { t } = useI18n();
const auth = useAuthStore();
const submitting = ref(false);
onMounted(() => {
  if (route.query.registration === 'succeeded') {
    showToast({ message: t('login.registrationSucceeded'), type: 'success' });
  }
  if (
    typeof route.query.dialCode === 'string' &&
    SUPPORTED_DIAL_CODES.includes(route.query.dialCode as DialCode)
  ) {
    dialCode.value = route.query.dialCode.startsWith('+')
      ? (route.query.dialCode as DialCode)
      : (`+${route.query.dialCode}` as DialCode);
  }
  if (typeof route.query.phone === 'string') form.phone = route.query.phone;
});

function selectDialCode(action: DialCodeAction) {
  dialCode.value = action.value;
  showDialCodes.value = false;
}

async function openRegistration() {
  await router.push({
    path: '/register',
    query: route.query.redirect ? { redirect: route.query.redirect } : {},
  });
}

async function submit() {
  if (submitting.value) return;
  if (!form.phone.trim()) {
    showToast({ message: t('login.phoneRequired'), type: 'fail' });
    return;
  }
  if (!form.password) {
    showToast({ message: t('login.passwordRequired'), type: 'fail' });
    return;
  }
  submitting.value = true;
  try {
    await auth.login({
      dialCode: dialCode.value,
      password: form.password,
      phone: form.phone,
    });
    await router.replace(resolveRedirect(route.query.redirect));
  } catch {
    // The request interceptor presents the localized business error.
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <main class="mobile-page login-page">
    <section class="login-page__hero">
      <NavBar
        class="login-page__nav"
        fixed
        left-arrow
        :border="false"
        placeholder
        :title="t('login.title')"
      >
        <template #right>
          <Locale />
        </template>
      </NavBar>

      <div class="login-page__hero-content">
        <div class="login-page__brand">
          <span class="login-page__brand-mark">
            <span aria-hidden="true">qi.</span>
          </span>
          <div>
            <h1 class="login-page__heading">{{ t('login.heading') }}</h1>
          </div>
        </div>
      </div>
    </section>

    <section class="login-page__content">
      <div class="login-page__panel">
        <p class="login-page__form-caption">{{ t('login.mode') }}</p>

        <van-form class="login-page__form" @submit="submit">
          <div class="login-page__field-group">
            <label class="login-page__field-label" for="login-phone">
              {{ t('login.phone') }}
            </label>
            <div class="login-page__phone-row">
              <button
                class="login-page__dial-code"
                type="button"
                :aria-label="t('login.dialCode')"
                @click="showDialCodes = true"
              >
                <span>{{ dialCode }}</span>
                <van-icon name="arrow-down" aria-hidden="true" />
              </button>
              <van-field
                id="login-phone"
                v-model="form.phone"
                class="login-page__phone-field"
                autocomplete="tel-national"
                clearable
                name="phone"
                :placeholder="t('login.phonePlaceholder')"
                type="tel"
              />
            </div>
          </div>

          <div class="login-page__field-group">
            <label class="login-page__field-label" for="login-password">
              {{ t('login.password') }}
            </label>
            <van-field
              id="login-password"
              v-model="form.password"
              class="login-page__field"
              autocomplete="current-password"
              clearable
              name="password"
              :placeholder="t('login.passwordPlaceholder')"
              :type="showPassword ? 'text' : 'password'"
            >
              <template #button>
                <van-icon
                  :name="showPassword ? 'eye-o' : 'closed-eye'"
                  role="button"
                  tabindex="0"
                  :aria-label="
                    showPassword
                      ? t('login.hidePassword')
                      : t('login.showPassword')
                  "
                  @click="showPassword = !showPassword"
                  @keydown.enter.prevent="showPassword = !showPassword"
                />
              </template>
            </van-field>
          </div>

          <div class="login-page__actions">
            <van-button
              class="login-page__primary"
              block
              :loading="submitting"
              :disabled="submitting"
              native-type="submit"
              type="primary"
            >
              {{ t('login.submit') }}
            </van-button>
            <button
              class="login-page__text-action"
              type="button"
              @click="openRegistration"
            >
              {{ t('login.register') }}
            </button>
          </div>
        </van-form>
      </div>
    </section>
  </main>

  <van-action-sheet
    v-model:show="showDialCodes"
    :actions="SUPPORTED_DIAL_CODES.map((code) => ({ name: code, value: code }))"
    :title="t('login.dialCode')"
    @select="selectDialCode"
  />
</template>

<style scoped lang="scss">
.login-page {
  min-height: 100dvh;
  overflow: hidden;
  background: var(--color-page-gradient);

  &__hero {
    background: transparent;
  }

  &__nav {
    --van-nav-bar-background: transparent;
    --van-nav-bar-icon-color: var(--color-text);
    --van-nav-bar-text-color: var(--color-text);
    --van-nav-bar-title-text-color: var(--color-text);

    position: relative;
    z-index: 1;
  }

  &__hero-content {
    padding: 22px var(--page-inset) 24px;
  }

  &__brand {
    display: flex;
    gap: 16px;
    align-items: center;
    color: var(--color-text);
  }

  &__brand-mark {
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 52px;
    height: 52px;
    font-size: 38px;
    font-weight: 650;
    color: var(--color-primary);
    letter-spacing: -0.04em;
  }

  &__heading {
    margin: 0;
    font-size: 30px;
    font-weight: 550;
    line-height: 1.2;
    letter-spacing: -0.025em;
  }

  &__content {
    padding: 0 var(--page-inset) max(28px, env(safe-area-inset-bottom));
  }

  &__panel {
    padding: 22px 18px;
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
  }

  &__form {
    display: grid;
    gap: 20px;
    margin-top: 20px;
  }

  &__field-group {
    display: grid;
    gap: 8px;
  }

  &__field-label {
    padding-left: 2px;
    font-size: 13px;
    font-weight: 650;
    line-height: 1.4;
    color: var(--color-text);
  }

  &__field,
  &__phone-row {
    min-height: 52px;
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
    min-height: 50px;
    padding: 0 10px 0 14px;
    font-size: 14px;
    color: var(--color-field-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-right: 1px solid
      color-mix(in srgb, var(--color-canvas) 12%, transparent);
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

  &__actions {
    display: grid;
    gap: 10px;
    margin-top: 4px;
  }

  &__primary {
    height: 52px;
    font-size: 16px;
    font-weight: 700;
    border: 0;
    border-radius: var(--radius-button);
    box-shadow: var(--shadow-panel);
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
    min-height: 50px;
    padding: 0 12px;
    background: var(--color-field);
  }

  :deep(.van-field.login-page__field) {
    background: var(--color-field);
  }

  :deep(.van-field__body),
  :deep(.van-field__control) {
    min-height: 48px;
  }

  :deep(.van-field__control) {
    font-size: 15px;
    color: var(--color-field-text);
  }

  :deep(.van-field__control::placeholder) {
    color: var(--color-field-muted);
    opacity: 1;
  }

  :deep(.van-field__button) {
    padding-left: 8px;
  }
}

.login-page__form-caption {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-2);
}
</style>
