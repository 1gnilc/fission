import type { PageResult } from '#/api/pagination';

import { computed, onScopeDispose, ref, shallowRef } from 'vue';

interface PaginationOptions<T> {
  loadPage: (request: {
    currentPage: number;
    pageSize: number;
    signal: AbortSignal;
  }) => Promise<PageResult<T>>;
  pageSize: number;
}

export function usePagination<T>({ loadPage, pageSize }: PaginationOptions<T>) {
  const items = shallowRef<T[]>([]);
  const loading = ref(false);
  const refreshing = ref(false);
  const finished = ref(false);
  const initialError = ref(false);
  const loadMoreError = ref(false);
  const refreshError = ref(false);
  const operation = ref<'loadMore' | 'refresh' | null>(null);
  const pending = computed(() => operation.value !== null);
  let nextPage = 1;
  let activeRequest: AbortController | undefined;

  function clearErrors() {
    initialError.value = false;
    loadMoreError.value = false;
    refreshError.value = false;
  }

  // Some lists present all paging failures through one retry control.
  const error = computed({
    get: () => initialError.value || loadMoreError.value || refreshError.value,
    set: (value: boolean) => {
      if (!value) clearErrors();
    },
  });

  function syncLoading() {
    loading.value = operation.value === 'loadMore';
    refreshing.value = operation.value === 'refresh';
  }

  async function load(action: 'loadMore' | 'refresh') {
    if (pending.value || (action === 'loadMore' && finished.value)) {
      // Vant can set loading before emitting its load/refresh event.
      syncLoading();
      return;
    }

    const controller = new AbortController();
    activeRequest = controller;
    operation.value = action;
    syncLoading();
    initialError.value = false;
    if (action === 'refresh') refreshError.value = false;
    else loadMoreError.value = false;
    const currentPage = action === 'refresh' ? 1 : nextPage;

    try {
      const page = await loadPage({
        currentPage,
        pageSize,
        signal: controller.signal,
      });
      if (activeRequest !== controller) return;

      items.value =
        currentPage === 1 ? page.list : [...items.value, ...page.list];
      nextPage = page.currentPage + 1;
      finished.value = page.currentPage >= page.totalPage;
      if (currentPage === 1) clearErrors();
    } catch {
      if (activeRequest !== controller) return;
      if (items.value.length === 0) initialError.value = true;
      else if (action === 'refresh') refreshError.value = true;
      else loadMoreError.value = true;
    } finally {
      if (activeRequest === controller) {
        activeRequest = undefined;
        operation.value = null;
        syncLoading();
      }
    }
  }

  function loadMore() {
    return load('loadMore');
  }

  function refresh() {
    return load('refresh');
  }

  function cancel() {
    const controller = activeRequest;
    activeRequest = undefined;
    controller?.abort();
    operation.value = null;
    syncLoading();
  }

  function reset() {
    cancel();
    items.value = [];
    nextPage = 1;
    finished.value = false;
    clearErrors();
  }

  onScopeDispose(cancel);

  return {
    cancel,
    error,
    finished,
    initialError,
    items,
    loading,
    loadMore,
    loadMoreError,
    pending,
    refresh,
    refreshError,
    refreshing,
    reset,
  };
}
