<script setup lang="ts">
import type { TabbarRouteName } from '#/types/vue-router';

import { computed } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

interface TabbarDestination {
  icon: string;
  name: TabbarRouteName;
  text: string;
}

const router = useRouter();
const route = useRoute();
const { t } = useI18n();
const activeTab = computed(() => route.meta.tabbarActive ?? String(route.name));

const tabs: TabbarDestination[] = [
  { icon: 'wap-home-o', name: 'home', text: 'tabbar.home' },
  {
    icon: 'chart-trending-o',
    name: 'market',
    text: 'tabbar.market',
  },
  { icon: 'friends-o', name: 'team', text: 'tabbar.team' },
  { icon: 'balance-o', name: 'fund', text: 'tabbar.fund' },
  { icon: 'contact-o', name: 'my', text: 'tabbar.my' },
];
</script>

<template>
  <van-tabbar
    class="mobile-tabbar"
    :model-value="activeTab"
    safe-area-inset-bottom
  >
    <van-tabbar-item
      v-for="tab in tabs"
      :key="tab.name"
      :icon="tab.icon"
      :name="tab.name"
      @click="router.push({ name: tab.name })"
    >
      {{ t(tab.text) }}
    </van-tabbar-item>
  </van-tabbar>
</template>

<style scoped lang="scss">
.mobile-tabbar {
  --van-tabbar-background: var(--color-nav);
  --van-tabbar-height: var(--mobile-tabbar-height);
  --van-tabbar-item-active-background: var(--color-nav);
  --van-tabbar-item-active-color: var(--color-accent);
  --van-tabbar-item-font-size: var(--mobile-tabbar-font-size);
  --van-tabbar-item-icon-size: var(--mobile-tabbar-icon-size);
  --van-tabbar-item-text-color: var(--color-text-2);

  left: 50%;
  max-width: var(--mobile-page-width);
  transform: translateX(-50%);
}
</style>
