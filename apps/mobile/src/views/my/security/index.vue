<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import {
  updateCustomerPassword,
  updateCustomerPaymentPassword,
} from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import { isValidCustomerPassword } from '#/views/my/password';

/** 支付密码编辑字段标识：原密码、新密码和确认密码。 */
type PaymentPasswordField = 'confirm' | 'current' | 'next';
/** 安全设置页面的业务分区：登录密码或共享支付密码。 */
type SecuritySection = 'login' | 'payment';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const { t } = useI18n();

onMounted(() => {
  if (auth.authenticated) void auth.getUserInfo().catch(() => undefined);
});

const loginPasswords = reactive({
  confirm: '',
  current: '',
  next: '',
});
const paymentPasswords = reactive<Record<PaymentPasswordField, string>>({
  confirm: '',
  current: '',
  next: '',
});
const activePaymentField = ref<PaymentPasswordField>('current');
const showKeyboard = ref(false);

/** 安全设置入口的展示配置。 */
const securityItems: Array<{
  /** 安全设置入口图标。 */
  icon: string;
  /** 入口名称的本地化消息键。 */
  label: string;
  /** 该入口对应登录密码或支付密码分区。 */
  section: SecuritySection;
}> = [
  { icon: 'lock', label: 'security.loginPassword', section: 'login' },
  {
    icon: 'shield-o',
    label: 'security.paymentPassword',
    section: 'payment',
  },
];
/** 支付密码编辑区域的字段配置。 */
const paymentFields: Array<{
  /** 原密码、新密码或确认密码的字段标识。 */
  field: PaymentPasswordField;
  /** 对应输入提示的本地化消息键。 */
  label: string;
}> = [
  { field: 'current', label: 'security.currentPassword' },
  { field: 'next', label: 'security.newPassword' },
  { field: 'confirm', label: 'security.confirmPassword' },
];

const section = computed<SecuritySection | undefined>(() => {
  if (route.name === 'my-security-login-password') return 'login';
  if (route.name === 'my-security-payment-password') return 'payment';
  return undefined;
});
const title = computed(() => {
  if (section.value === 'login') return t('security.changeLoginPassword');
  if (section.value === 'payment') return t('security.changePaymentPassword');
  return t('security.title');
});
const loginPasswordInvalid = computed(
  () =>
    loginPasswords.next.length > 0 &&
    !isValidCustomerPassword(loginPasswords.next),
);
const loginPasswordsMismatch = computed(
  () =>
    loginPasswords.confirm.length > 0 &&
    loginPasswords.confirm !== loginPasswords.next,
);
const canSubmitLoginPassword = computed(
  () =>
    loginPasswords.current.length > 0 &&
    isValidCustomerPassword(loginPasswords.next) &&
    loginPasswords.confirm === loginPasswords.next,
);
const paymentPasswordsMismatch = computed(
  () =>
    paymentPasswords.confirm.length === 6 &&
    paymentPasswords.confirm !== paymentPasswords.next,
);
const canSubmitPaymentPassword = computed(
  () =>
    paymentPasswords.next.length === 6 &&
    paymentPasswords.confirm === paymentPasswords.next &&
    (!auth.userInfo?.paymentPasswordSet ||
      paymentPasswords.current.length === 6),
);
const activePaymentPassword = computed({
  get: () => paymentPasswords[activePaymentField.value],
  set: (value: string) => {
    paymentPasswords[activePaymentField.value] = value
      .replaceAll(/\D/g, '')
      .slice(0, 6);
  },
});
const keyboardTitle = computed(() => {
  const field = paymentFields.find(
    ({ field }) => field === activePaymentField.value,
  );
  return field ? t(field.label) : '';
});

function isTransportUnknown(error: unknown) {
  return !(error && typeof error === 'object' && 'response' in error);
}

function selectPaymentField(field: PaymentPasswordField) {
  activePaymentField.value = field;
  showKeyboard.value = true;
}

async function submitLoginPassword() {
  if (!canSubmitLoginPassword.value) return;

  try {
    await updateCustomerPassword({
      currentPassword: loginPasswords.current,
      newPassword: loginPasswords.next,
    });
  } catch (error) {
    if (isTransportUnknown(error)) {
      Object.assign(loginPasswords, { confirm: '', current: '', next: '' });
      showToast({ message: t('security.unknown'), type: 'fail' });
    }
    return;
  }

  Object.assign(loginPasswords, { confirm: '', current: '', next: '' });
  showToast({ message: t('security.updated'), type: 'success' });
  await router.replace({ name: 'my-security' });
}

async function submitPaymentPassword() {
  if (!canSubmitPaymentPassword.value) return;

  try {
    await updateCustomerPaymentPassword({
      currentPassword: auth.userInfo?.paymentPasswordSet
        ? paymentPasswords.current
        : undefined,
      newPassword: paymentPasswords.next,
    });
  } catch (error) {
    if (isTransportUnknown(error)) {
      Object.assign(paymentPasswords, { confirm: '', current: '', next: '' });
      showKeyboard.value = false;
      showToast({ message: t('security.unknown'), type: 'fail' });
    }
    return;
  }

  Object.assign(paymentPasswords, { confirm: '', current: '', next: '' });
  showKeyboard.value = false;
  showToast({ message: t('security.updated'), type: 'success' });
  await auth.getUserInfo().catch(() => undefined);
  await router.replace({ name: 'my-security' });
}
</script>

<template>
  <main class="mobile-page security-page">
    <NavBar left-arrow :title="title" />

    <div
      class="mobile-page__content security-page__content"
      :class="{
        'security-page__content--keyboard-open':
          section === 'payment' && showKeyboard,
      }"
    >
      <nav
        v-if="!section"
        class="security-page__menu"
        :aria-label="t('security.options')"
      >
        <RouterLink
          v-for="item in securityItems"
          :key="item.section"
          class="security-page__entry"
          :data-security-section="item.section"
          :to="{
            name:
              item.section === 'login'
                ? 'my-security-login-password'
                : 'my-security-payment-password',
          }"
        >
          <span class="security-page__entry-icon" aria-hidden="true">
            <van-icon :name="item.icon" />
          </span>
          <span class="security-page__entry-label">{{ t(item.label) }}</span>
          <van-icon
            class="security-page__entry-arrow"
            name="arrow"
            aria-hidden="true"
          />
        </RouterLink>
      </nav>

      <form
        v-else-if="section === 'login'"
        class="security-page__form"
        @submit.prevent="submitLoginPassword"
      >
        <section class="security-page__panel">
          <van-field
            v-model="loginPasswords.current"
            autocomplete="current-password"
            class="security-page__field"
            :label="t('security.currentPassword')"
            maxlength="64"
            name="currentPassword"
            :placeholder="t('security.currentPassword')"
            type="password"
          />
          <van-field
            v-model="loginPasswords.next"
            autocomplete="new-password"
            class="security-page__field"
            :error="loginPasswordInvalid"
            :error-message="
              loginPasswordInvalid ? t('security.passwordRule') : ''
            "
            :label="t('security.newPassword')"
            maxlength="64"
            name="newPassword"
            :placeholder="t('security.newPassword')"
            type="password"
          />
          <van-field
            v-model="loginPasswords.confirm"
            autocomplete="new-password"
            class="security-page__field"
            :error="loginPasswordsMismatch"
            :error-message="
              loginPasswordsMismatch ? t('security.passwordMismatch') : ''
            "
            :label="t('security.confirmPassword')"
            maxlength="64"
            name="confirmPassword"
            :placeholder="t('security.confirmPassword')"
            type="password"
          />
        </section>

        <van-button
          block
          class="security-page__submit"
          :disabled="!canSubmitLoginPassword"
          native-type="submit"
          type="primary"
        >
          {{ t('security.submit') }}
        </van-button>
      </form>

      <form
        v-else
        class="security-page__form"
        @submit.prevent="submitPaymentPassword"
      >
        <section class="security-page__panel security-page__panel--payment">
          <div
            v-for="item in paymentFields"
            :key="item.field"
            class="security-page__payment-field"
          >
            <template
              v-if="
                auth.userInfo?.paymentPasswordSet || item.field !== 'current'
              "
            >
              <span class="security-page__payment-label">
                {{ t(item.label) }}
              </span>
              <div
                class="security-page__pin-control"
                role="button"
                tabindex="0"
                :aria-label="`${t(item.label)} ${paymentPasswords[item.field].length}/6`"
                @click="selectPaymentField(item.field)"
                @keydown.enter.prevent="selectPaymentField(item.field)"
                @keydown.space.prevent="selectPaymentField(item.field)"
              >
                <van-password-input
                  class="security-page__pin"
                  :error-info="
                    item.field === 'confirm' && paymentPasswordsMismatch
                      ? t('security.paymentPasswordMismatch')
                      : ''
                  "
                  :focused="showKeyboard && activePaymentField === item.field"
                  :value="paymentPasswords[item.field]"
                  @focus="selectPaymentField(item.field)"
                />
              </div>
            </template>
          </div>
        </section>

        <van-button
          block
          class="security-page__submit"
          :disabled="!canSubmitPaymentPassword"
          native-type="submit"
          type="primary"
        >
          {{ t('security.submit') }}
        </van-button>

        <van-number-keyboard
          v-model="activePaymentPassword"
          :maxlength="6"
          :show="showKeyboard"
          :title="keyboardTitle"
          @blur="showKeyboard = false"
        />
      </form>
    </div>
  </main>
</template>

<style scoped lang="scss">
.security-page {
  &__content {
    display: grid;
    gap: 20px;
    align-content: start;

    &--keyboard-open {
      padding-bottom: 280px;
    }
  }

  &__menu {
    display: grid;
    gap: 12px;
  }

  &__entry {
    display: grid;
    grid-template-columns: 44px minmax(0, 1fr) 20px;
    gap: 14px;
    align-items: center;
    min-height: 76px;
    padding: 14px 16px;
    color: var(--color-text);
    text-decoration: none;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__entry-icon {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    font-size: 23px;
    color: var(--color-primary);
    background: color-mix(in srgb, var(--color-primary) 12%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-primary) 24%, transparent);
    border-radius: 8px;
  }

  &__entry-label {
    min-width: 0;
    font-size: 16px;
    font-weight: 650;
    line-height: 22px;
    overflow-wrap: anywhere;
  }

  &__entry-arrow {
    justify-self: end;
    font-size: 18px;
    color: var(--color-text-2);
  }

  &__form {
    display: grid;
    gap: 20px;
  }

  &__panel {
    display: grid;
    gap: 14px;
    padding: 16px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;

    &--payment {
      gap: 20px;
    }
  }

  :deep(.van-field.security-page__field) {
    display: grid;
    gap: 6px;
    min-height: 82px;
    padding: 13px 15px;
    background: var(--color-field);
    border-radius: 8px;
  }

  :deep(.security-page__field .van-field__label) {
    width: auto;
    margin: 0;
    font-size: 12px;
    font-weight: 650;
    line-height: 18px;
    color: var(--color-field-muted);
  }

  :deep(.security-page__field .van-field__value) {
    min-width: 0;
  }

  :deep(.security-page__field .van-field__control) {
    font-size: 15px;
    line-height: 22px;
  }

  :deep(.security-page__field .van-field__error-message) {
    line-height: 17px;
  }

  &__payment-field {
    min-width: 0;
  }

  &__payment-label {
    display: block;
    font-size: 14px;
    font-weight: 650;
    line-height: 20px;
    color: var(--color-text);
  }

  &__pin-control {
    margin-top: 10px;
    border-radius: 8px;
  }

  :deep(.van-password-input.security-page__pin) {
    margin: 0;
  }

  :deep(.security-page__pin .van-password-input__security) {
    overflow: hidden;
    border-radius: 8px;
  }

  :deep(.van-number-keyboard) {
    right: 0;
    width: min(100%, var(--mobile-page-width));
    margin: 0 auto;
  }

  &__submit {
    min-height: 48px;
    font-weight: 650;
    border-radius: 8px;
  }

  &__entry:focus-visible,
  &__pin-control:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }

  &__entry:active {
    opacity: 0.78;
  }
}

@media (max-width: 359px) {
  .security-page {
    &__content {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__panel {
      padding: 12px;
    }
  }
}
</style>
