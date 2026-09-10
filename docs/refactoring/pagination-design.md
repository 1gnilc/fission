# Mobile 分页 hook 与 Finance Records 重构

状态：2026-09-10 完整 spec 已获用户确认并实施，验证结果见 [实施记录](review-notes.md#finance-records-业务页面独立分页机制共享--第-12-项实施记录)。用户已要求本地提交，不推送；提交记录以 Git 历史为准。依据为 [重构标准](standards.md) 第 1、8–11、18–20 条。

## 职责边界

在 `apps/mobile/src/composables/pagination.ts` 提供 `usePagination`。每个实例拥有一份列表及其分页生命周期；不接收 deposit、withdrawal、ledger 等业务类型，也不依赖路由、Store、翻译或具体组件。

hook 负责成功页码、追加、刷新替换、结束判断、请求互斥、失败状态、取消及过期响应隔离。页面负责查询条件、状态分组、搜索防抖、是否保留各标签结果、详情和列表展示。请求结果中的业务类型直接保留，不转换成统一 DisplayRecord。

## 请求契约

```ts
interface PaginationOptions<T> {
  pageSize: number;
  loadPage: (request: {
    currentPage: number;
    pageSize: number;
    signal: AbortSignal;
  }) => Promise<PageResult<T>>;
}
```

`T` 从 loadPage 返回值推断。现有 PageResult 已从 `api/core/customer.ts` 迁到 `api/pagination.ts` 并同步引用，没有第二份同义响应类型。金额、ID 和时间沿用所属 API 类型与协议。

pageSize 由页面明确传入；当前 Finance 和 News 使用 10，银行搜索使用 30。loader 负责将分页参数适配到现有 API 调用形式，以及读取所属页面的查询条件。signal 可交给支持取消的 API；不支持网络取消的请求仍由 hook 隔离过期结果。

## 返回值和操作

| 接口 | 职责 |
| --- | --- |
| items | 当前查询已成功加载的业务记录，类型为 T[] |
| pending | 是否存在当前有效请求；由 hook 管理，作为请求互斥依据 |
| loading / refreshing | 列表加载及下拉刷新交互状态，可接现有 Vant v-model；组件写入这些值不等于请求已经发起 |
| finished | 根据服务端返回页码与 totalPage 判断是否到末页 |
| initialError / loadMoreError / refreshError | 首次加载、追加与保留列表刷新失败；页面选择现有提示方式 |
| error | 从上述失败状态派生的单一错误入口，供 Finance 现有 Vant 列表重试控件使用；控件回写 false 时清理失败标记，不另存一份错误状态 |
| loadMore() | 从第一页开始，之后请求下一页并追加；已完成或请求中时跳过 |
| refresh() | 请求第一页；成功替换列表，失败保留现有列表和分页位置；请求中时跳过 |
| reset() | 取消并使旧请求失效，清空列表、分页及失败状态，不自动请求 |
| cancel() | 取消并使旧请求失效，清理进行中状态，保留已经加载的数据与分页位置 |

下一页编号是内部状态，调用者不手动递增。hook 不自动加载，也不自动 watch 查询条件；首屏由页面生命周期或现有列表组件的加载事件触发。

loading 和 refreshing 的最终值由有效请求阶段恢复。即使 Vant 先把 loading 设为 true 再发出 load 事件，hook 也必须根据独立的 pending 判断是否启动请求；跳过重复动作时不能留下没有请求的加载动画。

## 保持的执行语义

1. 只有有效请求成功后才更新列表、下一页编号和 finished；追加失败重试同一页。
2. 刷新期间保留旧列表；刷新失败后仍可继续旧列表的下一页。刷新失败提示保留到刷新重试或查询重置相应阶段，不因一次追加成功误报刷新已成功。
3. 首次加载无数据失败、已有数据追加失败及已有数据刷新失败分别记录；重试开始清理对应失败状态，第一页成功后清理已失效的失败状态。失败不生成空成功结果，不保存原始错误到 UI 状态；已有请求层的反馈职责保持。
4. reset、cancel 及所属 Vue scope 销毁会中止支持取消的请求，并使旧请求失效。旧请求的成功、失败和 finally 均不能改写新请求状态；主动取消不显示为读取失败。
5. hook 默认跳过请求中的刷新，保持 Finance、News 和 Team 的既有方式。银行搜索已有“刷新抢占请求”行为，由页面明确调用 cancel 后 refresh；不增加一个业务类型分支或全局抢占默认值。
6. 每个 hook 实例只代表一个查询结果集。查询变化须先 reset；页面负责何时重新加载，防止把不同条件的页面数据拼在一起。

## 页面接入示例

```ts
// 充值页内：status 是该分页实例所属标签的固定条件。
function createDepositPagination(status?: FinanceApi.DepositStatus) {
  return usePagination({
    pageSize: 10,
    loadPage: ({ currentPage, pageSize }) =>
      getDepositPage(currentPage, pageSize, status),
  });
}

// 余额账本：结果仍是 FinanceApi.LedgerEntry[]。
const ledger = usePagination({
  pageSize: 10,
  loadPage: ({ currentPage, pageSize }) =>
    getCustomerLedgerPage({ currentPage, pageSize }),
});

// 新闻列表：结果仍是 ContentApi.NewsSummary[]。
const news = usePagination({
  pageSize: 10,
  loadPage: ({ currentPage, pageSize }) =>
    getEnabledNewsPage({ currentPage, pageSize }),
});
```

Finance 现有充值和提现标签分别保留分页结果：页面在 setup 中为既定标签创建各自实例，并在标签首次访问时加载。hook 不拥有标签注册表或业务状态全集。资金首页和余额明细页继续复用真实的 LedgerRecords 组件；该组件内部使用账本分页实例。

Team 现有切换层级会清空并重新加载，不因接入 hook 改为按层级缓存。银行搜索继续由页面立即 reset、等待现有 300ms 防抖后加载；已选择的银行对象仍属于绑定流程。News 的三种失败提示仍由新闻页面展示。

## 实施与验证边界

第 12 项交付 hook 和充值、提现、账本三个业务的接入；其他分页页面是本次接口设计的实际参考，没有全量迁移。Market 当前循环获取全部分页后展示，与滚动追加列表不同，本轮保持。

充值记录页拥有状态标签、原始 Deposit 数据、详情、继续支付及交易号路由入口；提现记录页拥有分组标签、原始 Withdrawal 数据、详情和处理结果说明；LedgerRecords 只处理 LedgerEntry，继续在资金首页与余额明细页复用。三个业务没有统一 kind、DisplayRecord、混合详情状态或 detailKey 判别逻辑，也没有实施此前讨论的 detailText getter。旧的“整体移动并命名 FinanceRecords”方向已撤销。

充值和提现分别使用 deposit-records、withdrawal-records 样式，账本继续使用 ledger-records，保留原有视觉声明。四语言记录文案分别回到 deposit.record、withdraw.record 和 ledger；保留原文字内容，移除失效的混合详情标题映射。路由、业务请求和金额格式保持。

复用现有真实页面测试，验证三个 API 的业务数据、筛选、详情和账本分页刷新，并补充标签结果保留、交易号打开充值详情、详情重试及真实继续支付按钮接线。hook 的聚焦测试补充通用流程的确定性证据：追加失败不推进页码、刷新失败保留数据与续页位置、重置后旧响应及 finally 不污染新状态、取消和 scope 销毁的生命周期。HTTP mock 只提供分页结果或失败，不替代 hook 的决策。接入页面的 Vant 事件与状态协作由真实页面测试证明。

本项属于职责与写法重构，没有声称上述问题导致了新的线上事故。News、银行搜索和 Team 的当前差异分别可在 `news-view.test.ts`、`bank-account-view.test.ts`、`team-view.test.ts` 中核对；本轮未迁移这些页面，不能宣称 hook 已替代它们的完整业务流程。此次设计没有新增领域术语，也不需要 ADR。
