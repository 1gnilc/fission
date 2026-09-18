import { onScopeDispose, watch } from 'vue';

import { useAccessStore } from '@vben/stores';

import { createSharedComposable } from '@vueuse/core';

import { getAdminWithdrawalPendingCount } from '#/api/finance';
import { useMenuBadgeStore } from '#/store';

const PENDING_WORK_POLL_INTERVAL_MS = 20_000;
const WITHDRAWAL_MENU_PATH = '/customer/withdrawal';

function parsePendingCount(value: string) {
  if (!/^(0|[1-9]\d*)$/.test(value)) {
    return undefined;
  }

  const count = Number(value);
  return Number.isSafeInteger(count) ? count : undefined;
}

/** 在会话及提现菜单可用时共享一条待办轮询；每次请求结束后计时，避免慢请求叠加。 */
export const usePendingWork = createSharedComposable(() => {
  const accessStore = useAccessStore();
  const menuBadgeStore = useMenuBadgeStore();

  let activeToken: null | string = null;
  let pendingRequestController: AbortController | undefined;
  let generation = 0;
  let polling = false;
  let pollingTimer: ReturnType<typeof setTimeout> | undefined;

  function clearPollingTimer() {
    if (pollingTimer === undefined) {
      return;
    }

    clearTimeout(pollingTimer);
    pollingTimer = undefined;
  }

  function stopPolling(clearBadge: boolean = true) {
    polling = false;
    activeToken = null;
    // 令牌或菜单变化会撤销旧请求回写资格，避免上一会话的待办数出现在新会话。
    generation += 1;
    clearPollingTimer();
    pendingRequestController?.abort();
    pendingRequestController = undefined;

    if (clearBadge) {
      menuBadgeStore.setMenuBadgeCount(WITHDRAWAL_MENU_PATH, 0);
    }
  }

  async function queryPendingWithdrawal(expectedGeneration: number) {
    const requestController = new AbortController();
    pendingRequestController = requestController;
    let pendingCount: number | undefined;
    try {
      const response = await getAdminWithdrawalPendingCount(
        requestController.signal,
      );
      pendingCount = parsePendingCount(response.count);
    } catch {
      pendingCount = undefined;
    } finally {
      if (pendingRequestController === requestController) {
        pendingRequestController = undefined;
      }
    }

    if (!polling || generation !== expectedGeneration) {
      return;
    }

    // 查询失败或计数不可用时保留上次徽标，等待下轮恢复，不能把未知数量显示为零。
    if (pendingCount !== undefined) {
      menuBadgeStore.setMenuBadgeCount(WITHDRAWAL_MENU_PATH, pendingCount);
    }

    if (pollingTimer !== undefined) {
      return;
    }

    pollingTimer = setTimeout(() => {
      pollingTimer = undefined;
      if (polling && generation === expectedGeneration) {
        void queryPendingWithdrawal(expectedGeneration);
      }
    }, PENDING_WORK_POLL_INTERVAL_MS);
  }

  function startPolling(token: string) {
    if (polling && activeToken === token) {
      return;
    }

    if (polling || pollingTimer !== undefined) {
      stopPolling(false);
    }

    polling = true;
    activeToken = token;
    const expectedGeneration = ++generation;
    void queryPendingWithdrawal(expectedGeneration);
  }

  watch(
    () =>
      [
        accessStore.accessToken,
        accessStore.isAccessChecked,
        Boolean(accessStore.getMenuByPath(WITHDRAWAL_MENU_PATH)),
      ] as const,
    ([token, isAccessChecked, hasWithdrawalMenu]) => {
      if (token && isAccessChecked && hasWithdrawalMenu) {
        startPolling(token);
        return;
      }

      stopPolling();
    },
    { immediate: true },
  );

  onScopeDispose(() => stopPolling());
});
