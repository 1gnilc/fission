import type { CashBonusApi } from '#/api/core/cash-bonus';

import { computed, ref, watch } from 'vue';

import { defineStore } from 'pinia';

import {
  claimCashBonus,
  getCashBonusOffer,
  getCashBonusProgress,
  joinCashBonus,
} from '#/api/core/cash-bonus';

import { useAuthStore } from './auth';

type Feedback =
  | 'CLAIM_FAILED'
  | 'JOIN_FAILED'
  | 'SUCCESS'
  | 'VERIFY_CLAIM'
  | CashBonusApi.Outcome;

export const useCashBonusStore = defineStore('cashBonus', () => {
  const auth = useAuthStore();
  const session = computed(() =>
    auth.authenticated ? auth.sessionRevision : null,
  );
  const offer = ref<CashBonusApi.Offer>();
  const progress = ref<CashBonusApi.Progress>();
  const loading = ref(false);
  const loadFailed = ref(false);
  const progressIntro = ref(false);
  const action = ref<'claim' | 'join'>();
  const feedback = ref<Feedback>();
  const activity = computed(() =>
    session.value === null ? offer.value : progress.value,
  );
  const canAct = computed(
    () =>
      !loading.value &&
      !loadFailed.value &&
      !action.value &&
      feedback.value !== 'CHANGED' &&
      feedback.value !== 'VERIFY_CLAIM',
  );
  let controller = new AbortController();
  let reading: Promise<boolean> | undefined;

  watch(
    session,
    () => {
      controller.abort();
      controller = new AbortController();
      reading = undefined;
      offer.value = undefined;
      progress.value = undefined;
      loading.value = false;
      loadFailed.value = false;
      progressIntro.value = false;
      action.value = undefined;
      feedback.value = undefined;
    },
    { flush: 'sync' },
  );

  async function readActivity(signal: AbortSignal) {
    loading.value = true;
    try {
      if (session.value === null) {
        const result = await getCashBonusOffer(signal);
        if (signal.aborted) return false;
        offer.value = result;
      } else {
        const checkPayment = feedback.value === 'VERIFY_CLAIM';
        const result = await getCashBonusProgress(signal, checkPayment);
        if (signal.aborted) return false;
        const previous = progress.value;
        progress.value = result;
        if (checkPayment) {
          if (result.status === 'PAID') feedback.value = 'SUCCESS';
          else if (!result.enabled) feedback.value = 'CLOSED';
          else if (result.status === 'READY') {
            feedback.value =
              previous?.enabled &&
              previous.status === 'READY' &&
              result.settingsFingerprint !== previous.settingsFingerprint
                ? 'CHANGED'
                : 'CLAIM_FAILED';
          } else feedback.value = 'INELIGIBLE';
        } else if (
          feedback.value === 'CLAIM_FAILED' &&
          (!result.enabled ||
            result.status !== 'READY' ||
            (previous?.enabled &&
              previous.status === 'READY' &&
              result.settingsFingerprint !== previous.settingsFingerprint))
        ) {
          feedback.value = undefined;
        }
      }
      loadFailed.value = false;
      return true;
    } catch {
      if (!signal.aborted) loadFailed.value = true;
      return false;
    } finally {
      if (!signal.aborted) {
        loading.value = false;
        reading = undefined;
      }
    }
  }

  function refresh() {
    return action.value
      ? Promise.resolve(false)
      : (reading ??= readActivity(controller.signal));
  }

  async function reviewChanges() {
    if ((await refresh()) && feedback.value === 'CHANGED') dismissFeedback();
  }

  async function joinBonus() {
    if (
      !canAct.value ||
      !progress.value?.enabled ||
      progress.value.status !== 'NEW'
    ) {
      return;
    }
    const { signal } = controller;
    action.value = 'join';
    feedback.value = undefined;
    try {
      const result = await joinCashBonus(signal);
      if (signal.aborted) return;
      progress.value = result;
      feedback.value = result.outcome;
      progressIntro.value =
        result.enabled && result.status !== 'NEW' && result.status !== 'PAID';
    } catch {
      if (!signal.aborted) feedback.value = 'JOIN_FAILED';
    } finally {
      if (!signal.aborted) action.value = undefined;
    }
  }

  async function claim() {
    const current = progress.value;
    if (!canAct.value || !current?.enabled || current.status !== 'READY')
      return;
    const { signal } = controller;
    action.value = 'claim';
    feedback.value = undefined;
    try {
      const result = await claimCashBonus(current.settingsFingerprint, signal);
      if (signal.aborted) return;
      if (result) {
        progress.value = result;
        feedback.value = result.status === 'PAID' ? 'SUCCESS' : result.outcome;
      } else {
        feedback.value = 'CLAIM_FAILED';
        await readActivity(signal);
      }
    } catch {
      if (signal.aborted) return;
      feedback.value = 'VERIFY_CLAIM';
      await readActivity(signal);
    } finally {
      if (!signal.aborted) action.value = undefined;
    }
  }

  function dismissFeedback() {
    feedback.value = undefined;
  }

  return {
    action,
    activity,
    canAct,
    claim,
    dismissFeedback,
    feedback,
    joinBonus,
    loading,
    loadFailed,
    progress,
    progressIntro,
    refresh,
    reviewChanges,
    session,
  };
});
