import type { VipLevelProgress } from '#/api/core';

import { shallowRef, watch } from 'vue';

import { getVipLevelProgress } from '#/api/core';
import { useAuthStore } from '#/stores';

export type VipLevelProgressState =
  | { kind: 'guest' | 'loading' | 'unavailable' }
  | { kind: 'ready'; progress: VipLevelProgress };

export function useVipLevelProgress() {
  const auth = useAuthStore();
  const state = shallowRef<VipLevelProgressState>({ kind: 'guest' });
  let requestId = 0;

  async function loadProgress() {
    const id = ++requestId;
    if (!auth.authenticated) {
      state.value = { kind: 'guest' };
      return;
    }
    if (state.value.kind !== 'ready') state.value = { kind: 'loading' };
    try {
      const progress = await getVipLevelProgress();
      if (id === requestId) state.value = { kind: 'ready', progress };
    } catch {
      if (id === requestId) state.value = { kind: 'unavailable' };
    }
  }

  watch(() => auth.authenticated, loadProgress, { immediate: true });
  return { loadProgress, state };
}
