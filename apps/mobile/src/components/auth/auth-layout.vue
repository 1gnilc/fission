<script setup lang="ts">
import type { ActionSheetAction } from 'vant';

import { computed } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import { useAuthStore } from '#/stores';

/** 身份入口操作项，选择后进入客户登录。 */
type LoginAction = {
  /** 登录操作的固定标识 login。 */
  value: 'login';
} & ActionSheetAction;

defineOptions({ name: 'AuthLayout' });

const auth = useAuthStore();
const route = useRoute();
const router = useRouter();
const { t } = useI18n();

const actions = computed<LoginAction[]>(() => [
  { name: t('auth.openLogin'), value: 'login' },
]);
// 此处控制受保护页面是否挂载与登录提示；真正的 API 权限和资源归属仍由 Server 执行。
const loginRequired = computed(
  () => Boolean(route.meta.requiresAuth) && !auth.authenticated,
);

async function cancel() {
  await router.replace('/');
}

async function select(action: LoginAction) {
  if (action.value !== 'login') {
    return;
  }
  await router.push({
    path: '/login',
    query: { redirect: encodeURIComponent(route.fullPath) },
  });
}
</script>

<template>
  <RouterView v-slot="{ Component }">
    <component :is="Component" v-if="!loginRequired" />
  </RouterView>
  <van-action-sheet
    :actions="actions"
    :cancel-text="t('auth.cancel')"
    :close-on-click-overlay="false"
    :description="t('auth.loginRequiredDescription')"
    :safe-area-inset-bottom="true"
    :show="loginRequired"
    :title="t('auth.loginRequired')"
    teleport="body"
    @cancel="cancel"
    @select="select"
  />
</template>
