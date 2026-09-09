<script setup lang="ts">
import '@vben/styles/content-body';

defineOptions({ name: 'RichTextBody' });

defineProps<{
  content: string;
}>();
</script>

<template>
  <!-- Server validation owns the supported editorial HTML contract. -->
  <!-- eslint-disable-next-line vue/no-v-html -->
  <div class="content-body rich-text-body" v-html="content"></div>
</template>

<style scoped>
.rich-text-body {
  min-width: 0;
}
</style>
