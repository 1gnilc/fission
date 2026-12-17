<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue';

const props = withDefaults(
  defineProps<{
    animate?: boolean;
    label: string;
    max?: number;
    segments?: number;
    showValue?: boolean;
    value: number;
  }>(),
  { max: 100, segments: 0 },
);
const emit = defineEmits<{ intro: [] }>();
const shown = ref(props.animate ? 0 : props.value);
let frame: number | undefined;

function stopAnimation() {
  if (frame !== undefined) cancelAnimationFrame(frame);
}

onMounted(() => {
  if (!props.animate) return;
  emit('intro');
  if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
    shown.value = props.value;
    return;
  }

  const started = performance.now();
  function tick(now: number) {
    const fraction = Math.min(1, (now - started) / 1200);
    shown.value = Math.round(props.value * fraction);
    if (fraction < 1) frame = requestAnimationFrame(tick);
  }
  frame = requestAnimationFrame(tick);
});

watch(
  () => props.value,
  (value) => {
    stopAnimation();
    shown.value = value;
  },
);
onBeforeUnmount(stopAnimation);
</script>

<template>
  <span
    class="cash-bonus-progress"
    role="progressbar"
    :aria-label="label"
    :aria-valuemax="max"
    :aria-valuenow="Math.min(value, max)"
  >
    <span
      v-if="showValue"
      class="cash-bonus-progress__caption"
      aria-hidden="true"
    >
      <span>{{ label }}</span>
      <strong>{{ shown }}%</strong>
    </span>
    <span
      class="cash-bonus-progress__track"
      :class="{ 'cash-bonus-progress__track--segmented': segments }"
      :style="segments ? { '--segment-size': `${100 / segments}%` } : undefined"
    >
      <span
        class="cash-bonus-progress__fill"
        :style="{ width: `${Math.min(100, (shown / max) * 100)}%` }"
      ></span>
    </span>
  </span>
</template>

<style scoped lang="scss">
.cash-bonus-progress {
  display: grid;
  gap: 8px;
  width: 100%;
  min-width: 0;

  &__caption {
    display: flex;
    gap: 8px;
    align-items: baseline;
    justify-content: space-between;
    font-size: 13px;
    color: #c3dade;
  }

  &__caption strong {
    font-size: 18px;
    color: #ffe0a1;
  }

  &__track {
    height: 8px;
    overflow: hidden;
    background: color-mix(in srgb, #081c26 64%, var(--color-border));
    border-radius: 8px;
  }

  &__track--segmented {
    height: 6px;
    mask-image: repeating-linear-gradient(
      to right,
      #000 0 calc(var(--segment-size) - 4px),
      transparent calc(var(--segment-size) - 4px) var(--segment-size)
    );
  }

  &__fill {
    display: block;
    height: 100%;
    background: linear-gradient(90deg, #c99246, #ffeab5);
    border-radius: inherit;
  }
}
</style>
