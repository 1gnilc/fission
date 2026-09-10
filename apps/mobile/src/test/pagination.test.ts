import type { EffectScope } from 'vue';

import type { PageResult } from '#/api/pagination';

import { effectScope } from 'vue';

import { afterEach, describe, expect, it, vi } from 'vitest';

import { usePagination } from '#/composables/pagination';

const scopes: EffectScope[] = [];
type LoadPage = Parameters<typeof usePagination<string>>[0]['loadPage'];

afterEach(() => {
  for (const scope of scopes.splice(0)) scope.stop();
});

function setup(loadPage: LoadPage) {
  const scope = effectScope();
  scopes.push(scope);
  const pagination = scope.run(() => usePagination({ loadPage, pageSize: 10 }));
  if (!pagination) throw new Error('Pagination requires an active scope');
  return { pagination, scope };
}

function page(
  list: string[],
  currentPage = 1,
  totalPage = 1,
): PageResult<string> {
  return {
    currentPage,
    list,
    pageSize: 10,
    totalCount: list.length,
    totalPage,
  };
}

function deferredPage() {
  let resolve: (value: PageResult<string>) => void = () => {
    throw new Error('Promise is not initialized');
  };
  let reject: (reason: Error) => void = () => {
    throw new Error('Promise is not initialized');
  };
  const promise = new Promise<PageResult<string>>((accept, fail) => {
    resolve = accept;
    reject = fail;
  });
  return { promise, reject, resolve };
}

describe('pagination', () => {
  it('loads despite a pre-set UI flag and ignores concurrent actions and finished loads', async () => {
    const response = deferredPage();
    const loadPage = vi.fn<LoadPage>().mockReturnValue(response.promise);
    const { pagination } = setup(loadPage);

    pagination.loading.value = true;
    const loading = pagination.loadMore();
    await pagination.loadMore();
    pagination.refreshing.value = true;
    await pagination.refresh();
    expect(loadPage).toHaveBeenCalledTimes(1);
    expect(pagination.pending.value).toBe(true);
    expect(pagination.loading.value).toBe(true);
    expect(pagination.refreshing.value).toBe(false);

    response.resolve(page([], 1, 0));
    await loading;
    expect(pagination.finished.value).toBe(true);
    pagination.loading.value = true;
    await pagination.loadMore();
    expect(loadPage).toHaveBeenCalledTimes(1);
    expect(pagination.loading.value).toBe(false);
    expect(pagination.pending.value).toBe(false);
  });

  it('retries the failed page without losing records or advancing pagination', async () => {
    const loadPage = vi
      .fn<LoadPage>()
      .mockRejectedValueOnce(new Error('initial failure'))
      .mockResolvedValueOnce(page(['first'], 1, 2))
      .mockRejectedValueOnce(new Error('append failure'))
      .mockResolvedValueOnce(page(['second'], 2, 2));
    const { pagination } = setup(loadPage);
    await pagination.loadMore();
    expect(pagination.initialError.value).toBe(true);
    expect(pagination.loading.value).toBe(false);
    await pagination.loadMore();
    expect(pagination.initialError.value).toBe(false);
    await pagination.loadMore();
    expect(pagination.items.value).toEqual(['first']);
    expect(pagination.loadMoreError.value).toBe(true);
    expect(pagination.finished.value).toBe(false);
    await pagination.loadMore();
    expect(loadPage.mock.calls.map(([request]) => request.currentPage)).toEqual(
      [1, 1, 2, 2],
    );
    expect(pagination.items.value).toEqual(['first', 'second']);
    expect(pagination.loadMoreError.value).toBe(false);
    expect(pagination.finished.value).toBe(true);
  });

  it('retains the continuation and refresh failure until a first-page retry succeeds', async () => {
    const loadPage = vi
      .fn<LoadPage>()
      .mockResolvedValueOnce(page(['first'], 1, 2))
      .mockRejectedValueOnce(new Error('refresh failure'))
      .mockResolvedValueOnce(page(['second'], 2, 2))
      .mockResolvedValueOnce(page(['replacement']));
    const { pagination } = setup(loadPage);
    await pagination.loadMore();
    await pagination.refresh();
    expect(pagination.items.value).toEqual(['first']);
    expect(pagination.refreshError.value).toBe(true);
    expect(pagination.refreshing.value).toBe(false);
    await pagination.loadMore();
    expect(pagination.items.value).toEqual(['first', 'second']);
    expect(pagination.refreshError.value).toBe(true);
    expect(pagination.finished.value).toBe(true);
    await pagination.refresh();
    expect(loadPage.mock.calls.map(([request]) => request.currentPage)).toEqual(
      [1, 1, 2, 1],
    );
    expect(pagination.items.value).toEqual(['replacement']);
    expect(pagination.error.value).toBe(false);
  });

  it.each(['success', 'failure'])(
    'ignores an old query %s and cleanup while a new query loads',
    async (outcome) => {
      const oldResponse = deferredPage();
      const newResponse = deferredPage();
      const loadPage = vi
        .fn<LoadPage>()
        .mockResolvedValueOnce(page(['previous query'], 1, 2))
        .mockReturnValueOnce(oldResponse.promise)
        .mockReturnValueOnce(newResponse.promise);
      const { pagination } = setup(loadPage);
      await pagination.loadMore();
      const oldRequest = pagination.loadMore();
      pagination.reset();
      expect(pagination.items.value).toEqual([]);
      expect(loadPage.mock.calls[1]?.[0].signal.aborted).toBe(true);
      const newRequest = pagination.loadMore();
      if (outcome === 'success') oldResponse.resolve(page(['old']));
      else oldResponse.reject(new Error('old query failed'));
      await oldRequest;
      expect(pagination.items.value).toEqual([]);
      expect(pagination.error.value).toBe(false);
      expect(pagination.pending.value).toBe(true);
      expect(pagination.loading.value).toBe(true);
      newResponse.resolve(page(['new']));
      await newRequest;
      expect(pagination.items.value).toEqual(['new']);
      expect(
        loadPage.mock.calls.map(([request]) => request.currentPage),
      ).toEqual([1, 2, 1]);
    },
  );

  it('cancels an append without losing its position and permits an explicit refresh', async () => {
    const oldResponse = deferredPage();
    const loadPage = vi
      .fn<LoadPage>()
      .mockResolvedValueOnce(page(['first'], 1, 2))
      .mockReturnValueOnce(oldResponse.promise)
      .mockResolvedValueOnce(page(['second'], 2, 2))
      .mockResolvedValueOnce(page(['refreshed']));
    const { pagination } = setup(loadPage);
    await pagination.loadMore();
    const oldRequest = pagination.loadMore();
    pagination.cancel();
    expect(loadPage.mock.calls[1]?.[0].signal.aborted).toBe(true);
    expect(pagination.items.value).toEqual(['first']);
    expect(pagination.finished.value).toBe(false);
    await pagination.loadMore();
    expect(loadPage.mock.calls.map(([request]) => request.currentPage)).toEqual(
      [1, 2, 2],
    );
    expect(pagination.items.value).toEqual(['first', 'second']);
    await pagination.refresh();
    oldResponse.resolve(page(['old second page'], 2, 2));
    await oldRequest;
    expect(pagination.items.value).toEqual(['refreshed']);
    expect(pagination.error.value).toBe(false);
  });

  it('aborts on scope disposal and ignores the remaining response', async () => {
    const response = deferredPage();
    const loadPage = vi.fn<LoadPage>().mockReturnValue(response.promise);
    const { pagination, scope } = setup(loadPage);
    const request = pagination.loadMore();
    scope.stop();
    expect(loadPage.mock.calls[0]?.[0].signal.aborted).toBe(true);
    response.resolve(page(['late']));
    await request;
    expect(pagination.items.value).toEqual([]);
    expect(pagination.pending.value).toBe(false);
    expect(pagination.error.value).toBe(false);
  });
});
