<script setup lang="ts">
import { computed, defineAsyncComponent } from 'vue';

import { useAccess } from '@vben/access';

const STATISTICS_VIEWER_ROLE = 'statistics:viewer';
const DefaultDashboard = defineAsyncComponent(
  () => import('./components/default-dashboard.vue'),
);
const StatisticsDashboard = defineAsyncComponent(
  () => import('./components/statistics-dashboard.vue'),
);
const { hasAccessByRoles } = useAccess();

const showStatisticsDashboard = computed(() =>
  hasAccessByRoles([STATISTICS_VIEWER_ROLE]),
);
</script>

<template>
  <StatisticsDashboard
    v-if="showStatisticsDashboard"
    v-access:role="STATISTICS_VIEWER_ROLE"
  />
  <DefaultDashboard v-else />
</template>
