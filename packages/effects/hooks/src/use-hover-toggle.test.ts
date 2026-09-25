import { effectScope, ref } from 'vue';

import { expect, it, vi } from 'vitest';

import { useHoverToggle } from './use-hover-toggle';

it('cancels the pending initial close when hover control is disabled', () => {
  vi.useFakeTimers();
  const scope = effectScope();

  try {
    scope.run(() => {
      const target = ref(document.createElement('button'));
      const [open, controller] = useHoverToggle(target, 500);

      controller.disable();
      open.value = true;
      vi.advanceTimersByTime(500);

      expect(open.value).toBe(true);
    });
  } finally {
    scope.stop();
    vi.useRealTimers();
  }
});
