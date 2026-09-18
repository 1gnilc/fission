<script setup lang="ts">
import type { UploaderFileListItem } from 'vant';

import type { Theme } from '#/stores';

import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { onBeforeRouteLeave } from 'vue-router';

import { updateCustomerProfile } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { uploadImage } from '#/composables/use-image-upload';
import { useAuthStore, useThemeStore } from '#/stores';

/** 客户设置页可编辑或触发的设置项目标识。 */
type SettingKey = 'avatar' | 'cache' | 'email' | 'nickname' | 'theme';

/** 客户设置列表项的图标、标签和操作身份。 */
interface SettingItem {
  /** 设置项图标的强调色，可使用 CSS 变量。 */
  accent: string;
  /** 设置项图标名称。 */
  icon: string;
  /** 决定设置交互的业务标识。 */
  key: SettingKey;
  /** 设置项本地化标签的消息键。 */
  label: string;
}

/** 客户主题选择器中的显示选项。 */
interface ThemeOption {
  /** 主题名称的本地化消息键。 */
  label: string;
  /** 选择后保存的固定主题或跟随系统设置。 */
  value: Theme;
}

/** 客户设置页的资料展示草稿；可选响应字段统一转为空字符串，电话身份只读。 */
interface Profile {
  /** 头像受管图片对象键；没有头像时为空字符串。 */
  avatarObjectKey: string;
  /** 头像显示地址；没有头像时为空字符串。 */
  avatarUrl: string;
  /** 邮箱显示和编辑值；未设置时为空字符串。 */
  email: string;
  /** 客户昵称。 */
  nickname: string;
  /** 本地手机号，与国际电话区号共同构成客户身份。 */
  phone: string;
  /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
  dialCode: string;
}

const { t } = useI18n();
const auth = useAuthStore();
const themeStore = useThemeStore();
const profile = reactive<Profile>({
  avatarObjectKey: '',
  avatarUrl: '',
  dialCode: '',
  email: '',
  nickname: '',
  phone: '',
});
const settingGroups: SettingItem[][] = [
  [
    {
      accent: 'var(--color-primary)',
      icon: 'photograph',
      key: 'avatar',
      label: 'setting.avatar',
    },
    {
      accent: 'var(--color-success)',
      icon: 'edit',
      key: 'nickname',
      label: 'setting.nickname',
    },
    {
      accent: 'var(--color-info)',
      icon: 'envelop-o',
      key: 'email',
      label: 'setting.email',
    },
  ],
  [
    {
      accent: 'var(--color-warning)',
      icon: 'setting-o',
      key: 'theme',
      label: 'theme.label',
    },
    {
      accent: 'var(--color-danger)',
      icon: 'delete-o',
      key: 'cache',
      label: 'setting.clearCache',
    },
  ],
];
const themeOptions: ThemeOption[] = [
  { label: 'theme.light', value: 'light' },
  { label: 'theme.dark', value: 'dark' },
  { label: 'theme.system', value: 'system' },
];
const settingEditMessageKeys = {
  avatar: 'setting.edit.avatar',
  cache: 'setting.edit.cache',
  email: 'setting.edit.email',
  nickname: 'setting.edit.nickname',
} as const satisfies Record<Exclude<SettingKey, 'theme'>, string>;
const themeMessageKeys = {
  dark: 'theme.dark',
  light: 'theme.light',
  system: 'theme.system',
} as const satisfies Record<Theme, string>;
const activeSetting = ref<SettingKey>();
const showDialog = ref(false);
const saving = ref(false);
const savedProfile = reactive({ avatarObjectKey: '', email: '', nickname: '' });
const draftText = ref('');
const avatarFiles = ref<UploaderFileListItem[]>([]);
const dialogTitle = computed(() => {
  const setting = activeSetting.value;
  if (!setting) return '';
  return setting === 'theme'
    ? t('theme.label')
    : t(settingEditMessageKeys[setting]);
});
const isTextSetting = computed(() =>
  ['email', 'nickname'].includes(activeSetting.value ?? ''),
);

onMounted(() => {
  const customer = auth.userInfo;
  if (customer) applyCustomer(customer);
  if (auth.authenticated) {
    void auth
      .getUserInfo()
      .then(applyCustomer)
      .catch(() => undefined);
  }
});

function applyCustomer(customer: NonNullable<typeof auth.userInfo>) {
  profile.avatarObjectKey = customer.avatarObjectKey ?? '';
  profile.avatarUrl = customer.avatarUrl ?? '';
  profile.dialCode = customer.dialCode;
  profile.email = customer.email ?? '';
  profile.nickname = customer.nickname;
  profile.phone = customer.phone;
  savedProfile.avatarObjectKey = profile.avatarObjectKey;
  savedProfile.email = profile.email;
  savedProfile.nickname = profile.nickname;
}

function getSettingValue(key: SettingKey) {
  switch (key) {
    case 'avatar': {
      return '';
    }
    case 'cache': {
      return '';
    }
    case 'email': {
      return profile.email || t('setting.notSet');
    }
    case 'nickname': {
      return profile.nickname;
    }
    case 'theme': {
      return t(themeMessageKeys[themeStore.theme]);
    }
  }
}

function openSetting(key: SettingKey) {
  activeSetting.value = key;

  switch (key) {
    case 'avatar': {
      avatarFiles.value = profile.avatarUrl ? [{ url: profile.avatarUrl }] : [];
      break;
    }
    case 'email': {
      draftText.value = profile.email;
      break;
    }
    case 'nickname': {
      draftText.value = profile.nickname;
      break;
    }
  }

  showDialog.value = true;
}

async function confirmSetting() {
  switch (activeSetting.value) {
    case 'avatar': {
      const [avatar] = avatarFiles.value;
      if (!avatar) {
        profile.avatarObjectKey = '';
        profile.avatarUrl = '';
      } else if (avatar.file) {
        saving.value = true;
        try {
          const image = await uploadImage(avatar.file);
          profile.avatarObjectKey = image.objectKey;
          profile.avatarUrl = image.url;
        } catch {
          showToast({ message: t('setting.avatarUploadFailed'), type: 'fail' });
        } finally {
          saving.value = false;
        }
      }
      break;
    }
    case 'cache': {
      showToast(t('setting.cacheCleared'));
      break;
    }
    case 'email': {
      profile.email = draftText.value;
      break;
    }
    case 'nickname': {
      profile.nickname = draftText.value;
      break;
    }
    case 'theme': {
      break;
    }
  }
}

async function saveProfile() {
  if (
    saving.value ||
    !profile.nickname ||
    (profile.avatarObjectKey === savedProfile.avatarObjectKey &&
      profile.email === savedProfile.email &&
      profile.nickname === savedProfile.nickname)
  )
    return;
  saving.value = true;
  try {
    const nickname = profile.nickname;
    const email = profile.email;
    await updateCustomerProfile({
      avatarObjectKey: profile.avatarObjectKey || null,
      email: email || null,
      nickname,
    });
    await auth.getUserInfo().then(applyCustomer);
    showToast({ message: t('setting.saved'), type: 'success' });
  } catch {
    // Keep the edited profile values so the customer can correct and retry.
  } finally {
    saving.value = false;
  }
}

const profileDirty = computed(
  () =>
    profile.avatarObjectKey !== savedProfile.avatarObjectKey ||
    profile.email !== savedProfile.email ||
    profile.nickname !== savedProfile.nickname,
);
onBeforeRouteLeave(async () => {
  if (!profileDirty.value || saving.value) return true;
  try {
    await showConfirmDialog({
      cancelButtonText: t('setting.stay'),
      closeOnPopstate: false,
      confirmButtonText: t('setting.discard'),
      message: t('setting.unsavedChanges'),
      title: t('setting.title'),
    });
    return true;
  } catch {
    return false;
  }
});
onBeforeUnmount(() => {
  avatarFiles.value = [];
});

function formatPhoneIdentity() {
  return profile.dialCode
    ? `+${profile.dialCode} ${profile.phone}`
    : profile.phone;
}
</script>

<template>
  <main class="mobile-page setting-page">
    <NavBar left-arrow :title="t('setting.title')" />

    <div class="mobile-page__content setting-page__content">
      <template v-for="(group, groupIndex) in settingGroups" :key="groupIndex">
        <section
          class="setting-page__group"
          :aria-label="t('setting.groupLabel', { number: groupIndex + 1 })"
        >
          <button
            v-for="item in group"
            :key="item.key"
            class="setting-page__item"
            :class="{ 'setting-page__item--avatar': item.key === 'avatar' }"
            :data-setting="item.key"
            :style="{ '--setting-item-accent': item.accent }"
            type="button"
            @click="openSetting(item.key)"
          >
            <span class="setting-page__item-icon" aria-hidden="true">
              <van-icon :name="item.icon" />
            </span>
            <span class="setting-page__item-copy">
              <span class="setting-page__item-label">{{ t(item.label) }}</span>
              <span
                v-if="getSettingValue(item.key)"
                class="setting-page__item-value"
              >
                {{ getSettingValue(item.key) }}
              </span>
            </span>
            <span v-if="item.key === 'avatar'" class="setting-page__avatar">
              <img
                v-if="profile.avatarUrl"
                class="setting-page__avatar-image"
                :src="profile.avatarUrl"
                alt=""
              />
              <span v-else class="setting-page__avatar-fallback">N</span>
            </span>
            <van-icon
              class="setting-page__item-arrow"
              name="arrow"
              aria-hidden="true"
            />
          </button>
        </section>
        <template v-if="groupIndex === 0">
          <section class="setting-page__group setting-page__identity">
            <div class="setting-page__item setting-page__item--readonly">
              <span class="setting-page__item-icon" aria-hidden="true">
                <van-icon name="phone-o" />
              </span>
              <span class="setting-page__item-copy">
                <span class="setting-page__item-label">{{
                  t('setting.phone')
                }}</span>
                <span class="setting-page__item-value">{{
                  formatPhoneIdentity()
                }}</span>
              </span>
              <span class="setting-page__readonly-label">{{
                t('setting.readOnly')
              }}</span>
            </div>
          </section>

          <van-button
            block
            class="setting-page__save"
            :loading="saving"
            :disabled="saving || !profile.nickname || !profileDirty"
            type="primary"
            @click="saveProfile"
          >
            {{ t('setting.save') }}
          </van-button>
        </template>
      </template>
    </div>

    <van-dialog
      v-model:show="showDialog"
      class="setting-page__dialog"
      :title="dialogTitle"
      :show-cancel-button="activeSetting !== 'theme'"
      @confirm="confirmSetting"
    >
      <div class="setting-page__dialog-content">
        <van-uploader
          v-if="activeSetting === 'avatar'"
          v-model="avatarFiles"
          accept="image/*"
          :max-count="1"
          preview-size="96"
          :preview-full-image="false"
          reupload
          result-type="dataUrl"
          :upload-text="t('setting.chooseAvatar')"
        />

        <van-field
          v-else-if="isTextSetting"
          v-model="draftText"
          class="setting-page__dialog-field"
          clearable
          :name="activeSetting"
          :placeholder="dialogTitle"
          :type="activeSetting === 'email' ? 'email' : 'text'"
        />

        <van-radio-group
          v-else-if="activeSetting === 'theme'"
          v-model="themeStore.theme"
          class="setting-page__radio-options"
        >
          <van-radio
            v-for="option in themeOptions"
            :key="option.value"
            class="setting-page__radio-option"
            :name="option.value"
          >
            {{ t(option.label) }}
          </van-radio>
        </van-radio-group>

        <div
          v-else-if="activeSetting === 'cache'"
          class="setting-page__cache-confirmation"
        >
          <span class="setting-page__cache-icon" aria-hidden="true">
            <van-icon name="delete-o" />
          </span>
          <p>{{ t('setting.cacheConfirmation') }}</p>
        </div>
      </div>
    </van-dialog>
  </main>
</template>

<style scoped lang="scss">
.setting-page {
  &__content {
    display: grid;
    gap: 14px;
    align-content: start;
    padding: 16px 12px 24px;
  }

  &__group {
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
    box-shadow: 0 8px 24px rgb(7 21 34 / 14%);
  }

  &__item {
    display: grid;
    grid-template-columns: 40px minmax(0, 1fr) auto 16px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 66px;
    padding: 10px 14px 10px 12px;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: transparent;
    border: 0;

    & + & {
      border-top: 1px solid var(--color-border);
    }

    &--avatar {
      min-height: 78px;
    }

    &:active {
      background: var(--color-surface-alt);
    }

    &:focus-visible {
      position: relative;
      outline: 2px solid var(--setting-item-accent);
      outline-offset: -2px;
    }
  }

  &__item-icon {
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    font-size: 21px;
    color: var(--setting-item-accent);
    background: var(--color-surface-alt);
    border-radius: 8px;
  }

  &__item-copy {
    display: grid;
    gap: 4px;
    min-width: 0;
  }

  &__item-label {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 15px;
    font-weight: 600;
    line-height: 20px;
    white-space: nowrap;
  }

  &__item-value {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 13px;
    line-height: 18px;
    color: var(--color-text-2);
    white-space: nowrap;
  }

  &__item-arrow {
    grid-column: 4;
    justify-self: center;
    font-size: 16px;
    color: var(--color-text-2);
  }

  &__avatar {
    display: grid;
    grid-column: 3;
    place-items: center;
    width: 48px;
    height: 48px;
    overflow: hidden;
    background: var(--color-surface-deep);
    border: 2px solid var(--color-border);
    border-radius: 50%;
  }

  &__avatar-image {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  &__avatar-fallback {
    font-size: 19px;
    font-weight: 750;
    color: var(--color-text);
  }

  &__dialog-content {
    display: grid;
    place-items: center;
    min-height: 132px;
    padding: 20px;
  }

  &__dialog-field {
    width: 100%;
    border-radius: 8px;
  }

  &__radio-options {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
    width: 100%;
  }

  :deep(.setting-page__radio-option) {
    width: 100%;
    min-width: 0;
    min-height: 44px;
    padding: 10px 14px;
    background: var(--color-surface-alt);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  :deep(.setting-page__radio-option .van-radio__label) {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    line-height: 20px;
    white-space: nowrap;
  }

  &__cache-confirmation {
    display: grid;
    gap: 12px;
    justify-items: center;
    color: var(--color-text-2);
    text-align: center;

    p {
      margin: 0;
      font-size: 14px;
      line-height: 21px;
    }
  }

  &__cache-icon {
    display: grid;
    place-items: center;
    width: 52px;
    height: 52px;
    font-size: 25px;
    color: var(--color-danger);
    background: color-mix(in srgb, var(--color-danger) 12%, transparent);
    border-radius: 50%;
  }

  :deep(.van-dialog) {
    max-width: min(88vw, 360px);
    overflow: hidden;
    border-radius: 8px;
  }

  :deep(.van-dialog__header) {
    padding-top: 20px;
    font-size: 17px;
    font-weight: 650;
  }

  :deep(.van-uploader__upload),
  :deep(.van-uploader__preview-image) {
    border-radius: 8px;
  }
}

@media (max-width: 359px) {
  .setting-page {
    &__item {
      grid-template-columns: 38px minmax(0, 1fr) auto 14px;
      gap: 9px;
      padding-inline: 10px;
    }

    &__item-icon {
      width: 38px;
      height: 38px;
    }
  }
}
</style>
