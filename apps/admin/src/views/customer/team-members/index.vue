<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { Page, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { $t } from '#/locales';

import Members from './members.vue';

const route = useRoute();
const router = useRouter();
const customerId = computed(() => String(route.params.customerId));
</script>

<template>
  <Page auto-content-height>
    <div class="customer-descendants">
      <header class="customer-descendants__header">
        <VbenButton
          class="customer-descendants__back"
          variant="outline"
          @click="router.push({ name: 'CustomerList' })"
        >
          <IconifyIcon icon="lucide:arrow-left" class="mr-2 size-4" />
          {{ $t('page.customer.actions.backToList') }}
        </VbenButton>
      </header>
      <Members
        :key="customerId"
        :customer-id="customerId"
        class="min-h-0 flex-1"
      />
    </div>
  </Page>
</template>

<style scoped>
.customer-descendants {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  height: 100%;
}

.customer-descendants__header {
  display: flex;
  flex-wrap: wrap;
  gap: 1rem;
  align-items: center;
  justify-content: space-between;
}

.customer-descendants__back {
  flex-shrink: 0;
}
</style>
