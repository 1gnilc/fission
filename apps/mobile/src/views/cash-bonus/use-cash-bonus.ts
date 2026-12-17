import { onMounted, watch } from 'vue';
import { useRouter } from 'vue-router';

import { useEventListener } from '@vueuse/core';

import { useCashBonusStore } from '#/stores/cash-bonus';

export function useCashBonus(onRefresh?: () => Promise<void>) {
  const bonus = useCashBonusStore();
  const refresh = onRefresh ?? bonus.refresh;

  onMounted(refresh);
  watch(() => bonus.session, refresh);
  useEventListener(document, 'visibilitychange', () => {
    if (document.visibilityState === 'visible') void refresh();
  });
  useEventListener(window, 'pageshow', ({ persisted }) => {
    if (persisted) void refresh();
  });

  return bonus;
}

export function useCashBonusSignIn() {
  const router = useRouter();
  return () =>
    router.push({
      name: 'login',
      query: { redirect: encodeURIComponent('/cash-bonus') },
    });
}
