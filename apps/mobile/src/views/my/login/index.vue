<script setup lang="ts">
import type { ActionSheetAction } from 'vant';

import type { DialCode } from '#/views/my/auth';

import { onMounted, reactive, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import HeroImage from '#/assets/images/auth/hero-background.webp';
import Logo from '#/assets/images/logo/logo-alt.png';
import Locale from '#/components/locale/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { resolveRedirect } from '#/router/redirect';
import { useAuthStore } from '#/stores';
import { SUPPORTED_DIAL_CODES } from '#/views/my/auth';

/** 电话区号选择项，附带实际提交时使用的所选区号。 */
type DialCodeAction = {
  /** 包含前导 + 的界面区号；API 请求前去除 +。 */
  value: DialCode;
} & ActionSheetAction;

/** 客户手机号和登录密码草稿，国际区号由独立选项维护。 */
interface LoginForm {
  /** 客户登录密码；空字符串表示尚未输入。 */
  password: string;
  /** 所选国际区号下的本地手机号，不包含区号。 */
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
const heroStyle = {
  backgroundImage: `linear-gradient(135deg, rgb(8 30 48 / 24%), rgb(8 30 48 / 86%)), url(${HeroImage})`,
};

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
    <section class="login-page__hero" :style="heroStyle">
      <NavBar
        class="login-page__nav"
        fixed
        left-arrow
        :border="false"
        :placeholder="false"
        :title="t('login.title')"
      >
        <template #right>
          <Locale />
        </template>
      </NavBar>

      <div class="login-page__hero-content">
        <div class="login-page__brand">
          <span class="login-page__brand-mark">
            <img :src="Logo" :alt="t('home.title')" />
          </span>
          <div>
            <span class="login-page__brand-name">{{ t('home.title') }}</span>
            <h1 class="login-page__heading">{{ t('login.heading') }}</h1>
          </div>
        </div>
      </div>
    </section>

    <section class="login-page__content">
      <div class="login-page__panel">
        <div
          class="login-page__mode"
          role="tablist"
          :aria-label="t('login.title')"
        >
          <span class="login-page__mode-active" role="tab" aria-selected="true">
            {{ t('login.mode') }}
          </span>
          <van-icon
            class="login-page__mode-icon"
            name="shield-o"
            :aria-label="t('login.mode')"
          />
        </div>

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
  --login-gutter: clamp(12px, 4vw, 20px);

  min-height: 100dvh;
  overflow: hidden;
  background: var(--color-canvas);

  @media (max-width: 359px) {
    --login-gutter: 12px;

    &__panel {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__hero {
      min-height: 232px;
    }
  }

  @media (min-width: 600px) {
    &__panel {
      padding-right: 24px;
      padding-left: 24px;
    }
  }

  @media (max-height: 620px) {
    &__hero {
      min-height: 202px;
    }

    &__hero-content {
      bottom: 24px;
    }

    &__brand-mark {
      width: 48px;
      height: 48px;

      img {
        width: 44px;
        height: 44px;
      }
    }

    &__heading {
      font-size: 24px;
    }
  }

  &__hero {
    position: relative;
    min-height: 258px;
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
    right: var(--login-gutter);
    bottom: 36px;
    left: var(--login-gutter);
    z-index: 1;
  }

  &__brand {
    display: flex;
    gap: 14px;
    align-items: center;
    width: min(100%, 360px);
    margin: 0 auto;
    color: #fff;
  }

  &__brand-mark {
    display: grid;
    flex: none;
    place-items: center;
    width: 58px;
    height: 58px;
    overflow: hidden;
    background: rgb(255 255 255 / 92%);
    border: 1px solid rgb(255 255 255 / 34%);
    border-radius: 16px;
    box-shadow: 0 12px 28px rgb(0 0 0 / 24%);

    img {
      width: 54px;
      height: 54px;
      object-fit: contain;
    }
  }

  &__brand-name {
    display: block;
    font-size: 12px;
    font-weight: 700;
    line-height: 1.2;
    text-transform: uppercase;
    letter-spacing: 0.08em;
    opacity: 0.76;
  }

  &__heading {
    margin: 4px 0 0;
    font-size: clamp(26px, 7vw, 34px);
    font-weight: 750;
    line-height: 1.15;
    letter-spacing: 0;
  }

  &__content {
    position: relative;
    z-index: 2;
    width: min(100%, 560px);
    padding: 0 var(--login-gutter) max(28px, env(safe-area-inset-bottom));
    margin: -18px auto 0;
  }

  &__panel {
    padding: 20px 14px 24px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 20px 20px 0 0;
    box-shadow: 0 -12px 32px rgb(0 0 0 / 14%);
  }

  &__mode {
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 46px;
    padding: 4px 6px 4px 4px;
    background: var(--color-surface-alt);
    border-radius: 12px;
  }

  &__mode-active {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    min-height: 38px;
    padding: 0 18px;
    font-size: 14px;
    font-weight: 700;
    color: #fff;
    background: var(--color-primary);
    border-radius: 9px;
    box-shadow: 0 5px 12px rgb(251 111 48 / 24%);
  }

  &__mode-icon {
    margin-right: 8px;
    font-size: 20px;
    color: var(--color-text-2);
  }

  &__form {
    display: grid;
    gap: 18px;
    margin-top: 22px;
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
    box-shadow: 0 8px 18px rgb(251 111 48 / 22%);
  }

  &__text-action {
    min-height: 44px;
    padding: 0;
    font-size: 14px;
    font-weight: 600;
    color: var(--color-text-2);
    text-align: center;
    text-decoration: none;
    cursor: pointer;
    background: transparent;
    border: 0;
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
</style>
