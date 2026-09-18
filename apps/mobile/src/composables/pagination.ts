import type { PageResult } from '#/api/pagination';

import { computed, onScopeDispose, ref, shallowRef } from 'vue';

/** 客户业务列表的分页加载契约，支持独立取消过期请求。 */
interface PaginationOptions<T> {
  /** 按给定页码和页大小查询记录，调用方应透传取消信号。 */
  loadPage: (request: {
    /** 本次请求页码，从 1 开始。 */
    currentPage: number;
    /** 本次请求每页记录数。 */
    pageSize: number;
    /** 列表销毁或请求被替代时使用的取消信号。 */
    signal: AbortSignal;
  }) => Promise<PageResult<T>>;
  /** 本列表每页加载的记录数。 */
  pageSize: number;
}

/** 串行管理列表分页；仅成功响应推进页码，追加或刷新失败保留原记录与可重试位置。 */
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

  // 部分列表共用一个重试入口，但内部仍区分首屏、追加和刷新失败，不能把失败当作空结果。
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
      // Vant 可能先修改 loading 再发出事件，拒绝并发操作时需恢复真实操作状态。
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
    // 先撤销回写资格再取消；即使取消后 Promise 仍返回，也不能污染下一次加载。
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
