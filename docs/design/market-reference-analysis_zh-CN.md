# Market 参考站点初步分析

## 采集范围

- 参考站点：`https://www.novumaivip.com/#/pages/my/market`
- 采集日期：2026-08-13
- 浏览器：AdsPower 指纹浏览器，配置文件 37，profile ID `k1f658vy`
- 账号状态：使用用户提供的已认证账号进行只读浏览
- 变更约束：未确认任何加入设备、开始工作或资金转出操作；所有涉及资金或状态变化的操作均停留在弹层/确认之前
- 本文性质：当前仅记录看到的页面、字段、请求和行为，不作为已确认的 Novum 业务规则

## 页面与入口

| 页面 | 入口/参数 | 当前观察 |
| --- | --- | --- |
| Market 主页面 | `/pages/my/market` | 展示 10 个 Device 计划；底部有 Home、Market、Team、Fund、My 五项导航 |
| Capital details | `/pages/my/orderhistory?id=14..23` | 每个设备卡片均有入口；当前账号打开后只显示标题 `Capital details`，没有可见记录字段 |
| Order list | `/pages/my/orderlog` | 从 Market 顶部图标进入；当前账号页面为空白，无可见字段或记录 |
| Fund 导航 | `alert::To be opened` | 不是 Market 子页，但主导航中的 Fund 当前仅弹出“待开放”提示 |

## Market 主页面

### 页面结构

页面顶部显示 `NOVUM AI` 和订单/资金明细入口；主体为按 Device 1 至 Device 10 排列的计划卡片。每张卡片依次显示工作周期、试用金额、余额、昨日收益、累计收益，并提供 Capital details、加入/开始工作和 TRANSFER OUT 操作。

### 计划展示字段

| 字段 | 观察到的含义/展示 | 当前响应中的示例 |
| --- | --- | --- |
| `id` | 计划/商品 ID，也是 Capital details 的查询参数 | `14..23` |
| `name` | 计划名称前缀 | `Device` |
| `viplv` | 计划等级 | `1..10` |
| `deposit` | 计划的试用/加入金额 | `3000, 10000, 30000, 90000, 250000, 800000, 2000000, 3000000, 4000000, 5000000` |
| `lock_up` / `lock` | 锁定/工作总周期 | `365` |
| `lock_type` | 周期展示单位；前端 `1=分钟，2=小时，3=实际天数/总天数` | `3` |
| `actual_day` | 当前已工作天数 | Device 1 为 `9`，其余为 `0` |
| `yield` | 计划收益率配置字段 | `5` |
| `yield_type` | 收益率类型配置字段 | `0` |
| `worktimeweek` | 工作日配置 | `1,2,3,4,5,6` |
| `number` | 计划数量/可持有数量相关字段 | `1` |
| `status` | 计划启用状态 | `1` |
| `openness` | 计划开放状态字段 | Device 1-9 为 `1`，Device 10 为 `0` |
| `is_experience` | 是否体验计划，影响加入后的按钮状态 | 当前响应均为 `0` |
| `deposit_return` | 到期/本金返还相关配置字段 | 大多数为 `1`，Device 9 为 `2` |
| `is_commission` | 是否参与佣金/推荐相关配置字段 | `1` |
| `jiesuan_type` / `jiesuan_time` | 结算方式和结算时间配置字段 | `2` / `1` |
| `sort` | 展示排序字段 | `90` 递减至 `9` |
| `pic` | 设备计划图片 URL | 每个等级一张图片 |
| `progressCount` / `successCount` | 进度/成功数量字段 | Device 1 为 `1/0`，其余为 `0/0` |
| `show_btn` | 当前计划按钮文案 | `start work` 或 `JOIN NOW` |
| `show_btn_open` | 按钮状态；前端按 `0=仅展示工作中，1=加入，2=开始工作` 分支渲染 | Device 1 为 `2`，其余为 `1` |
| `show_btn_background` | 当前按钮颜色 | 加入/开始工作为橙色，工作中为灰色 |
| `balance` | 该计划可转出余额 | Device 1-10 当前均为 `0` |
| `earnyesterday` | 该计划昨日收益 | 当前均为 `0` |
| `earntotal` | 该计划累计收益 | Device 1 为 `1350`，其余为 `0` |

### 当前账号看到的计划快照

| 设备 | 加入金额 NGN | 工作进度 | 余额 | 昨日收益 | 累计收益 | 当前动作 |
| --- | ---: | --- | ---: | ---: | ---: | --- |
| Device 1 | 3,000 | 9/365 Day | 0 | 0 | 1,350 | start work |
| Device 2 | 10,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 3 | 30,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 4 | 90,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 5 | 250,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 6 | 800,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 7 | 2,000,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 8 | 3,000,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 9 | 4,000,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |
| Device 10 | 5,000,000 | 0/365 Day | 0 | 0 | 0 | JOIN NOW |

## 交互与业务流程

### 页面加载

1. Market 页面调用 `GET ApiProducts/getprolist`，参数包含 `pagenum`。
2. 返回计划数组后直接渲染卡片；前端根据 `lock_type` 拼接工作周期展示文本。
3. 当前页面还会加载语言包和通用初始化数据，初始化数据包含品牌信息、底部导航配置及当前 `session_id`。本文不保存会话值。

### 加入计划

- 入口：计划卡片的 `JOIN NOW`。
- 代码中对应请求：`POST ApiGoodsOrder/createorder`，请求体为 `{ id }`。
- 成功后按 `is_experience` 更新计划按钮：体验计划直接进入工作中状态，否则切换为 `start work`。
- 本次浏览中点击加入入口出现了一个无文案的确认对话框，未点击确认；因此确认框的真实触发来源和服务端返回文案仍待后续确认。
- 未观察到订单号、支付渠道、支付密码或明确的失败原因展示。

### 开始工作

- 入口：计划卡片的 `start work`。
- 代码中对应请求：`POST ApiGoodsOrder/startwork`，请求体为 `{ id }`。
- 成功后按钮变为工作中且不可操作，计划卡片继续显示工作天数和收益字段。
- 服务端返回状态 `-5` 时，前端打开提示框；提示框可带 `work_message_link`，确认后打开在线联系地址。当前未执行该请求，未确认具体触发条件。

### 资金转出

- 入口：每张计划卡片的 `TRANSFER OUT`。
- 弹层字段：当前计划 `balance`、转出金额数字输入、减号、加号、`confirm`。
- 初始金额为 `0`；加号最多增加到当前计划余额，减号最低不小于 `0`；输入框是数字类型并允许小数步长。
- 代码中对应请求：`POST /ApiGoodsOrder/transferout`，请求体为 `{ gid: info.id, money: quantity3 }`。
- 金额为 `0` 时不提交，请求前端提示 `transfermoneymas` 对应的本地化消息。
- 成功后关闭弹层、重新加载计划列表；失败仅提示返回消息。此次未填写金额或提交。

### Capital details 与 Order list

- Capital details 使用计划 `id` 跳转到 `/pages/my/orderhistory?id={id}`。
- 顶部订单图标跳转到 `/pages/my/orderlog`。
- 当前账号对这些页面的实际结果分别是“只有标题”和“空白页”；页面字段、分页、筛选、订单状态需要后续从接口或其他账号状态确认。

## 可见信息架构与视觉事实

- 页面为深色工作区，主色包含深蓝背景、紫色导航选择色和橙色操作按钮。
- 计划以纵向重复卡片展示；卡片包含设备图片、等级标签、五组信息行和底部三个操作区域。
- 底部固定五项导航：Home、Market、Team、Fund、My；Market 为当前选中项。
- 主页面没有显式余额总览、计划筛选、排序控件、收益图表或分页控件。
- 当前已看到的文案为英语；接口同时加载了语言包，因此语言切换和文案键仍需在更大范围盘点中确认。

## 观察到的状态模型（尚未确认）

```text
JOIN NOW --createorder--> start work --startwork--> working
working --时间/收益变化--> actual_day, balance, earnyesterday, earntotal
working --transferout(money)--> 计划余额减少 / 资金记录增加
```

前端还存在 `show_btn_open=0/1/2`、`is_experience`、`status`、`openness` 等配置状态，但它们与服务端领域状态的准确关系尚未确认。`lock_up`、`deposit_return`、`yield`、`jiesuan_*` 和 `is_commission` 的结算含义也不能仅凭页面展示确定。

## 待后续逐题确认的问题

1. “Device/计划”是购买型产品、租赁型设备、收益订单，还是三者的组合？
2. `deposit` 是否是加入时一次性支付的本金，是否可退回，何时退回？
3. `yield=5` 的单位、计算周期、结算时点和收益上限是什么？
4. `actual_day`、`lock_up` 与暂停、提前退出、到期之间是什么关系？
5. 加入计划、开始工作、转出收益是否允许重复、并发或跨设备操作？
6. `balance`、`earnyesterday`、`earntotal` 的资金来源、币种精度和账本映射是什么？
7. Capital details 和 Order list 的真实记录字段、状态、分页及筛选是什么？
8. `show_btn_open`、`openness`、`status`、`is_experience` 的权威来源和优先级是什么？
9. Market 与现有 Fund/Customer Balance Ledger 的边界是什么？

以上问题保留为发现清单，尚未在本阶段作答或写入领域词汇表。
