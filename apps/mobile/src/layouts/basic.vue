<script setup lang="ts">
import { useRoute } from 'vue-router';

import { AuthLayout } from '#/components/auth';
import Tabbar from '#/components/tabbar/index.vue';

const route = useRoute();
</script>

<template>
  <div
    class="mobile-layout"
    :class="{ 'mobile-layout--tabbar': route.meta.tabbar }"
  >
    <AuthLayout />
    <Tabbar v-if="route.meta.tabbar" />
  </div>
</template>

<style scoped lang="scss">
.mobile-layout {
  min-height: 100vh;
  min-height: 100dvh;

  &--tabbar {
    padding-bottom: calc(
      var(--mobile-tabbar-height) + var(--mobile-tabbar-inset) + 16px +
        env(safe-area-inset-bottom)
    );
  }
}
</style>
