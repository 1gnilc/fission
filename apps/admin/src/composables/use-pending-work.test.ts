import type { VueWrapper } from '@vue/test-utils';

import { flushPromises, mount } from '@vue/test-utils';
import { defineComponent, h, nextTick } from 'vue';

import { useAccessStore } from '@vben/stores';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getAdminWithdrawalPendingCount } from '#/api/finance';
import { useMenuBadgeStore } from '#/store';

import { usePendingWork } from './use-pending-work';

const api = vi.hoisted(() => ({
  getAdminWithdrawalPendingCount: vi.fn(),
}));

vi.mock('#/api/finance', () => api);

const POLLING_INTERVAL_MS = 20_000;
const WITHDRAWAL_MENU_PATH = '/customer/withdrawal';

function deferred<T>() {
  let resolve!: (value: PromiseLike<T> | T) => void;
  const promise = new Promise<T>((promiseResolve) => {
    resolve = promiseResolve;
  });
  return { promise, resolve };
}

function enablePendingWithdrawalPolling() {
  const accessStore = useAccessStore();
  accessStore.setAccessMenus([
    {
      name: 'Withdrawal',
      path: WITHDRAWAL_MENU_PATH,
    },
  ]);
  accessStore.setAccessToken('access-token');
  accessStore.setIsAccessChecked(true);
}

function mountPendingWork() {
  return mount(
    defineComponent({
      name: 'PendingWorkHost',
      setup() {
        usePendingWork();
        return () => h('div');
      },
    }),
  );
}

describe('pending Admin work polling', () => {
  let wrappers: VueWrapper[];

  beforeEach(() => {
    setActivePinia(createPinia());
    vi.useFakeTimers();
    vi.clearAllMocks();
    wrappers = [];
  });

  afterEach(() => {
    wrappers.forEach((wrapper) => wrapper.unmount());
    vi.useRealTimers();
  });

  it('waits for an authenticated checked menu and then queries immediately', async () => {
    api.getAdminWithdrawalPendingCount.mockResolvedValue({ count: '6' });
    wrappers.push(mountPendingWork());

    await flushPromises();
    expect(getAdminWithdrawalPendingCount).not.toHaveBeenCalled();

    enablePendingWithdrawalPolling();
    await nextTick();
    await flushPromises();

    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledOnce();
    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(6);
  });

  it('does not query when the authenticated Admin cannot access the withdrawal menu', async () => {
    const accessStore = useAccessStore();
    accessStore.setAccessToken('access-token');
    accessStore.setIsAccessChecked(true);
    api.getAdminWithdrawalPendingCount.mockResolvedValue({ count: '6' });
    wrappers.push(mountPendingWork());
    await flushPromises();
    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS * 2);

    expect(getAdminWithdrawalPendingCount).not.toHaveBeenCalled();
  });

  it('waits twenty seconds after completion before querying again', async () => {
    enablePendingWithdrawalPolling();
    api.getAdminWithdrawalPendingCount.mockResolvedValue({ count: '2' });
    wrappers.push(mountPendingWork());
    await flushPromises();

    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS - 1);
    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledOnce();

    await vi.advanceTimersByTimeAsync(1);
    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledTimes(2);
  });

  it('shares one polling loop across multiple callers', async () => {
    enablePendingWithdrawalPolling();
    api.getAdminWithdrawalPendingCount.mockResolvedValue({ count: '2' });

    wrappers.push(mountPendingWork(), mountPendingWork());
    await flushPromises();

    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledOnce();
    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS);
    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledTimes(2);
  });

  it('restarts one polling loop when the access token changes', async () => {
    enablePendingWithdrawalPolling();
    const initialRequest = deferred<{ count: string }>();
    api.getAdminWithdrawalPendingCount
      .mockReturnValueOnce(initialRequest.promise)
      .mockResolvedValue({ count: '2' });
    wrappers.push(mountPendingWork());
    await flushPromises();
    const initialSignal = api.getAdminWithdrawalPendingCount.mock.calls[0]?.[0];

    useAccessStore().setAccessToken('refreshed-access-token');
    await nextTick();
    await flushPromises();

    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledTimes(2);
    expect(initialSignal?.aborted).toBe(true);
    expect(api.getAdminWithdrawalPendingCount.mock.calls[1]?.[0]?.aborted).toBe(
      false,
    );
    initialRequest.resolve({ count: '9' });
    await flushPromises();
    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS);
    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledTimes(3);
  });

  it('does not overlap a slow request with another polling request', async () => {
    enablePendingWithdrawalPolling();
    const firstRequest = deferred<{ count: string }>();
    api.getAdminWithdrawalPendingCount
      .mockReturnValueOnce(firstRequest.promise)
      .mockResolvedValue({ count: '4' });
    wrappers.push(mountPendingWork());
    await flushPromises();

    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS * 2);
    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledOnce();

    firstRequest.resolve({ count: '3' });
    await flushPromises();
    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS);

    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledTimes(2);
  });

  it('preserves the previous badge after failure and recovers on the next poll', async () => {
    enablePendingWithdrawalPolling();
    useMenuBadgeStore().setMenuBadgeCount(WITHDRAWAL_MENU_PATH, 8);
    api.getAdminWithdrawalPendingCount
      .mockRejectedValueOnce(new Error('temporarily unavailable'))
      .mockResolvedValueOnce({ count: '5' });
    wrappers.push(mountPendingWork());
    await flushPromises();

    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(8);

    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS);

    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(5);
  });

  it('clears the withdrawal badge when no pending work remains', async () => {
    enablePendingWithdrawalPolling();
    useMenuBadgeStore().setMenuBadgeCount(WITHDRAWAL_MENU_PATH, 8);
    api.getAdminWithdrawalPendingCount.mockResolvedValue({ count: '0' });
    wrappers.push(mountPendingWork());
    await flushPromises();

    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(0);
  });

  it.each(['not-a-count', '-1', '9007199254740992'])(
    'keeps the previous badge when the pending count is invalid: %s',
    async (count) => {
      enablePendingWithdrawalPolling();
      useMenuBadgeStore().setMenuBadgeCount(WITHDRAWAL_MENU_PATH, 8);
      api.getAdminWithdrawalPendingCount.mockResolvedValue({ count });
      wrappers.push(mountPendingWork());
      await flushPromises();

      expect(
        useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
      ).toBe(8);
    },
  );

  it('stops, clears the badge, and discards an in-flight response on logout', async () => {
    enablePendingWithdrawalPolling();
    useMenuBadgeStore().setMenuBadgeCount(WITHDRAWAL_MENU_PATH, 8);
    const request = deferred<{ count: string }>();
    api.getAdminWithdrawalPendingCount.mockReturnValue(request.promise);
    wrappers.push(mountPendingWork());
    await flushPromises();
    const signal = api.getAdminWithdrawalPendingCount.mock.calls[0]?.[0];

    useAccessStore().setAccessToken(null);
    await nextTick();

    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(0);
    expect(signal?.aborted).toBe(true);

    request.resolve({ count: '12' });
    await flushPromises();
    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS);

    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledOnce();
    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(0);
  });

  it('stops and discards an in-flight response when the withdrawal menu is removed', async () => {
    enablePendingWithdrawalPolling();
    useMenuBadgeStore().setMenuBadgeCount(WITHDRAWAL_MENU_PATH, 8);
    const request = deferred<{ count: string }>();
    api.getAdminWithdrawalPendingCount.mockReturnValue(request.promise);
    wrappers.push(mountPendingWork());
    await flushPromises();
    const signal = api.getAdminWithdrawalPendingCount.mock.calls[0]?.[0];

    useAccessStore().setAccessMenus([]);
    await nextTick();

    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(0);
    expect(signal?.aborted).toBe(true);

    request.resolve({ count: '12' });
    await flushPromises();
    await vi.advanceTimersByTimeAsync(POLLING_INTERVAL_MS);

    expect(getAdminWithdrawalPendingCount).toHaveBeenCalledOnce();
    expect(
      useMenuBadgeStore().menuBadgeCountByPath.get(WITHDRAWAL_MENU_PATH),
    ).toBe(0);
  });
});
