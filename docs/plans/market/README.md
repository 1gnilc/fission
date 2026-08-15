# Market 收益产品模块需求规格

## 文档状态

- 状态：核心业务发现已完成，等待显式确认共同理解
- 范围：产品分类、Product、客户收益产品订单、客户收益产品流水、购买、完成工作任务和收益转出
- 实现状态：在用户确认共同理解前不得开始实现
- 事实来源：本文档是本轮需求拷问中所有已确认业务规则的单一来源

## 范围边界

- Market 向 Customer 提供可购买的收益产品。
- Customer 手动购买 Product，购买当天起可在每个 UTC 自然日手动完成一次工作任务并获得收益。
- 系统不自动完成工作，不允许补做错过日期的工作。
- 购买本金永久留在订单中；只有已产生且尚未转出的收益可以转入 Customer 可用余额。
- Admin 维护 Product Category 和 Product；具体接口路径、页面布局、菜单权限、查询筛选与分页属于下一阶段设计。

## 术语与代码命名

| 领域术语 | 英文 | 代码/API 命名 | 定义 |
| --- | --- | --- | --- |
| 收益产品 | Earning Product | `product` | 具有分类、等级、周期、本金金额、每日收益率和启用状态的可购买市场产品 |
| 产品分类 | Product Category | `category` | 组织 Product 的分类 |
| 产品分类编码 | Product Category Code | `category.code` | Product Category 的全局唯一业务编码；Product 自身没有 `code` |
| 产品等级 | Product Level | `level` | Product 在所属分类内的等级；不同于 Referral Level |
| 每日收益率 | Daily Earning Rate | `dailyEarningRate` | 按 UTC 自然日从订单本金计算收益的百分比 |
| 客户收益产品订单 | Customer Earning Product Order | `order` | Customer 一次成功购买 Product 后形成的有期限记录 |
| 产品订单号 | Product Order Number | `orderNo` | 服务端生成的全局唯一、不可变订单展示标识 |
| 客户收益产品流水 | Customer Earning Product Ledger Entry | `ledger` | 订单的一次本金转入、收益产生或收益转出记录 |
| 收益余额 | Earning Balance | `earningBalance` | 一个订单已产生但尚未转入 Customer 可用余额的收益 |
| 购买 | Purchase | `purchase` | 扣减 Customer 可用余额并创建订单的操作 |
| 完成工作任务 | Complete Daily Work | `completeWork` | 为一个进行中订单领取当前 UTC 自然日收益的操作；页面按钮可显示“开始工作” |
| 转入 | Transfer-in | `TRANSFER_IN` | 购买本金进入订单；不是充值，也不是收益 |
| 收益 | Earning | `EARNING` | 一次成功 `completeWork` 产生的订单收益 |
| 转出 | Transfer-out | `TRANSFER_OUT` | 将订单收益余额的指定金额转入 Customer 可用余额；不是银行提现 |
| 已被使用 | Used | `used` 仅作领域判断 | Product 历史上至少成功创建过一个订单；一旦成立永不回退 |
| 工作自然日 | Work Date | `workDate` | 用于每日工作唯一性判断的 UTC 日历日期 |

旧页面中的 Device、Device Plan、Join 和 Activate 不是 Market 领域术语。代码和页面统一使用 `product`；领域文档使用“收益产品”。

## 数据模型

### Product Category

持久化业务字段：

| 字段 | 规则 |
| --- | --- |
| `name` | 全局唯一的分类名称 |
| `code` | 全局唯一的产品分类编码 |

Product Category 不设置状态字段。

### Product

持久化业务字段：

| 字段 | 规则 |
| --- | --- |
| `categoryId` | 引用有效 Product Category；创建后不可修改 |
| `name` | 全局唯一的 Product 名称 |
| `image` | 必填的 Managed Image Object Key |
| `periodDays` | Product 周期，整数天 |
| `amount` | 购买所需 NGN 本金金额 |
| `dailyEarningRate` | 每日收益百分比 |
| `level` | 所属分类内的 Product Level；创建后不可修改 |
| `status` | `ENABLED` 或 `DISABLED` |

Product 只保存 `categoryId`，不冗余保存 `categoryName` 或 `categoryCode`。查询时关联 Product Category 返回分类信息。

Product 自身没有 `code` 字段。

### Customer Earning Product Order

持久化业务字段：

| 字段 | 规则 |
| --- | --- |
| `id` | 内部主键 |
| `orderNo` | 服务端生成、全局唯一、不可变，以字符串返回 |
| `customerId` | 购买 Customer |
| `productId` | 被购买 Product |
| `startTime` | 购买成功时间，UTC 时间戳 |
| `endTime` | 到期边界，UTC 时间戳 |
| `completedDays` | 成功完成工作任务的累计天数 |
| `amount` | 购买时实际从 Customer 可用余额扣减的本金 |
| `earnedAmount` | 累计已产生收益，只增不减 |
| `earningBalance` | 尚未转出的收益余额 |
| `lastEarning` | 最近一次成功完成工作产生的收益 |
| `lastEarningDate` | 最近一次成功完成工作的 UTC Work Date；从未完成时为 `null` |

订单不持久化 `status`、`periodDays` 或 `dailyEarningRate`。

订单 `amount` 是实际资金事实，不是 Product 展示快照。购买时使用 Product 当前 `periodDays` 计算并固定 `endTime`；完成工作时关联 Product 读取 `dailyEarningRate`。Product 一旦被使用，其经济字段不可修改，因此订单收益语义保持稳定。

新订单默认：

```text
completedDays = 0
earnedAmount = 0.00
earningBalance = 0.00
lastEarning = 0.00
lastEarningDate = null
```

### Customer Earning Product Ledger Entry

持久化字段：

| 字段 | 规则 |
| --- | --- |
| `id` | 流水主键 |
| `orderId` | 权威订单关联 |
| `orderNo` | 创建流水时从订单复制的不可变冗余字段 |
| `customerId` | 创建流水时从订单复制的不可变冗余字段 |
| `productId` | 创建流水时从订单复制的不可变冗余字段 |
| `level` | 创建流水时从 Product 复制的不可变 Product Level |
| `type` | `EARNING`、`TRANSFER_IN` 或 `TRANSFER_OUT` |
| `amount` | 始终为正数；资金方向由 `type` 表达 |
| `workDate` | 仅 `EARNING` 填写 UTC Work Date；其他类型为 `null` |
| `createTime` | 流水创建 UTC 时间戳 |

冗余字段全部由服务端生成，不接受客户端传值，创建后不得修改。

数据库可使用以下稳定数值映射，Java 枚举负责封装；API 只返回语义化字符串：

```text
1 = EARNING
2 = TRANSFER_IN
3 = TRANSFER_OUT
```

## 字段校验

### 名称

- Product Category `name` 和 Product `name` 均为 `1..100` 个 Unicode 字符。
- 允许内部空格；禁止首尾空格、控制字符和纯空白值。
- Product Category 名称全局唯一；Product 名称全局唯一。
- 唯一性按大小写不敏感比较，例如 `Gold Plan` 与 `gold plan` 冲突。
- 后端不执行 trim、大小写转换或其他归一化；通过校验的值按提交原样保存。

### Product Category Code

- 长度为 `1..64`。
- 必须匹配 `^[A-Z][A-Z0-9_]{0,63}$`。
- 后端不自动 trim 或转大写；不符合格式时直接拒绝。

### Product Level

- `level` 是 `1..255` 的整数。
- 同一个 Product Category 中 `(categoryId, level)` 唯一。
- 等级不要求连续，可以存在 `1、3、10`。
- 等级不隐含价格、收益率、Customer 权限或其他业务规则。

### Product Period

- 字段名为 `periodDays`，单位固定为整数天。
- 有效范围为 `1..3650`。
- 不允许 `0`、负数或小数，也不设置额外单位字段。

### Product Amount

- 使用 Platform Currency NGN 和现有 Financial Amount Rule。
- 有效范围为 `0.01..9999999999.99`，最多两位小数。
- 不允许零金额免费 Product。
- API 不接受包含 `₦`、逗号或其他展示格式字符的金额字符串。

### Daily Earning Rate

- 单位是百分比，不是小数倍数。
- 有效范围为 `0.01..100.00`，最多两位小数。
- API 值 `0.50` 表示 `0.50%`。
- 使用精确十进制类型，不使用二进制浮点数。

### Product Image

- `image` 必填，保存一个已确认存在的 Managed Image Object Key，不保存公共 URL。
- 查询响应由服务端解析为客户端可访问的图片 URL。
- Product 被使用后仍可修改图片；订单和流水查询会显示最新图片。

### Product Status

- API 枚举为 `ENABLED` 和 `DISABLED`，不暴露魔法数字。
- 创建 Product 时必须显式提交 `status`，不设置隐式默认。
- Admin 可在 Product 任意生命周期切换状态。

## Product Category 生命周期

- `name` 和 `code` 分别全局唯一。
- 没有任何 Product 引用时，`name`、`code` 均可修改，分类可物理删除。
- 存在任何 Product 引用时：
  - `name` 仍可修改；
  - `code` 不可修改；
  - 分类不可删除。
- Product 是否已有订单不影响分类引用判断；只要 Product 存在即算引用。
- 所有引用该分类的未使用 Product 被物理删除后，分类重新允许删除。
- Product Category 物理删除后，原 `name` 和 `code` 立即释放，可供新分类使用。
- 分类名称变更后，Product、订单和流水查询均显示最新名称。

### 修改能力归属

- 后端是 Product Category 字段可修改性与删除资格的唯一权威，必须根据提交操作发生时的当前引用关系动态判断。
- Product Category `name` 始终可编辑，前端可正常提供编辑能力。
- Product Category `code` 是否可修改取决于当前是否存在 Product 引用；前端不得以已加载的旧数据自行作最终判断。
- 分类是否可删除同样由后端在删除事务中检查当前 Product 引用。
- 前端可以根据后端返回的当前状态改善交互，但后端必须在每次修改和删除时重新校验，不能依赖前端禁用或隐藏操作保证规则。
- 动态判断失败时，后端返回稳定的“已被使用，无法修改”或“已被使用，无法删除”业务错误。

## Product 生命周期

### 唯一性

- Product `name` 全局唯一，包括已使用 Product 的改名操作。
- `(categoryId, level)` 对当前存在的 Product 唯一。
- 未使用 Product 物理删除后，名称和 `(categoryId, level)` 组合立即释放，可重新使用。

### 已被使用

- 任意 Customer Earning Product Order 成功创建后，Product 即为 Used。
- Used 是永久历史事实；所有订单到期后也不会回退。
- 不需要单独保存完整 Product 快照。

### 修改矩阵

| 字段 | 未使用 Product | 已使用 Product |
| --- | --- | --- |
| `categoryId` | 不可修改 | 不可修改 |
| `level` | 不可修改 | 不可修改 |
| `name` | 可修改，仍需全局唯一 | 可修改，仍需全局唯一 |
| `image` | 可修改 | 可修改 |
| `periodDays` | 可修改 | 不可修改 |
| `amount` | 可修改 | 不可修改 |
| `dailyEarningRate` | 可修改 | 不可修改 |
| `status` | 可修改 | 可修改 |

### 修改能力归属

- 后端是 Product 字段可修改性与删除资格的唯一权威，必须根据提交操作发生时的最新 Product 使用状态动态判断。
- `categoryId` 和 `level` 创建后永久不可修改，前端编辑页面直接禁用这两个字段。
- `periodDays`、`amount` 和 `dailyEarningRate` 是否可修改取决于 Product 是否已被使用；前端不得根据已加载的旧状态自行作最终判断。
- `name`、`image` 和 `status` 始终可编辑，但仍由后端执行唯一性、格式、图片有效性及状态值校验。
- Product 是否可删除由后端在删除事务中检查是否已被使用。
- 前端可以根据后端返回的当前状态改善交互，但后端必须在每次修改和删除时重新校验，不能依赖前端禁用或隐藏操作保证规则。
- 动态判断失败时，后端返回稳定的“已被使用，无法修改”或“已被使用，无法删除”业务错误。

### 删除与禁用

- 未使用 Product 可物理删除。
- 已使用 Product 永远不可删除，响应“已被使用，无法删除”。
- 修改已冻结字段时响应“已被使用，无法修改”。
- `DISABLED` 只禁止新购买。
- Product 禁用不改变已有订单，不阻止已有订单 `completeWork` 或 `transferOut`。
- 到期后再次购买要求 Product 当时为 `ENABLED`。

Admin 修改或删除 Product 与 Customer 首次购买发生竞争时，事务结果必须保持一致：成功购买所使用的 `amount`、`periodDays` 和 `dailyEarningRate` 必须属于同一份有效 Product 配置；一旦首个订单提交，经济字段即不可再修改。

## 购买流程

### 前置条件

- 调用方是已认证且允许发起 Customer 操作的 Customer。
- Customer Payment Password 验证成功。
- Product 存在且为 `ENABLED`。
- Customer 当前可用余额不小于 Product `amount`。
- 同一 Customer 对同一 Product 当前不存在进行中订单。

订单是否进行中由当前 UTC 时间与 `endTime` 判断，不读取持久化状态。

### 同产品订单约束

- 同一 Customer 对同一 Product 最多只有一个进行中订单。
- 旧订单到期后可立即再次购买同一 Product。
- 同一 Customer 可同时购买不同 Product。
- 不同 Customer 可同时购买同一 Product。
- 重复或并发购买请求中只能一个成功；其他请求返回“该产品已有进行中订单”，不得重复扣款或写流水。

当前部署边界是单体、单 JVM。购买服务采用最小 JVM keyed lock：

```java
private final Striped<Lock> locks = Striped.lock(1024);

public ProductOrder purchase(Long customerId, Long productId) {
    Lock lock = locks.get(hash(customerId, productId));
    lock.lock();
    try {
        return transactionTemplate.execute(
            status -> doPurchase(customerId, productId)
        );
    } finally {
        lock.unlock();
    }
}
```

- 锁粒度由 `customerId + productId` 决定。
- `TransactionTemplate` 返回后事务已经提交或回滚，再释放 JVM 锁。
- 不增加锁组件、事务代理服务、数据库 Guard 表或分布式锁。
- `Striped` 哈希碰撞只会使无关购买短暂串行，不影响正确性。
- Customer 余额扣减仍使用 `balance >= amount` 的数据库条件更新，防止超扣。
- 在部署第二个应用实例前必须重新设计跨进程并发控制；JVM 锁不支持多实例。

### 时间边界

- `startTime` 是购买事务成功时的 UTC 时间戳。
- 购买所在 UTC 日期算第一个可工作自然日。
- `periodDays = N` 时，可工作日期为购买 UTC 日期起连续 `N` 个自然日。
- `endTime` 是最后一个可工作日期次日的 `00:00:00 UTC`。
- 有效工作区间为 `[startTime, endTime)`。

示例：Product 周期为 3 天，Customer 于 `2026-08-13 23:50 UTC` 购买：

```text
可工作日期：2026-08-13、2026-08-14、2026-08-15
endTime：2026-08-16 00:00:00 UTC
```

即使购买当日只剩 10 分钟，错过后也不能补做该日期。

### 原子效果

购买成功必须在一个数据库事务内完成：

1. 验证 Customer Payment Password、Product、余额和进行中订单约束。
2. 生成全局唯一且不编码 Customer、Product 或日期语义的 `orderNo`。
3. 创建 Customer Earning Product Order。
4. 从 Customer 可用余额扣减 Product `amount`。
5. 创建一条 `TRANSFER_IN` Customer Earning Product Ledger Entry，金额等于订单 `amount`。
6. 创建一条 Customer Balance Ledger 支出记录：
   - `type = PRODUCT_PURCHASE`
   - `direction = EXPENSE`
   - `businessReference` 指向对应的 `TRANSFER_IN` 产品流水 ID。

任何一步失败必须整体回滚，不保留订单、余额变化或任一流水。

### 本金规则

- Product `amount`、Customer 余额扣款、订单 `amount` 和 `TRANSFER_IN.amount` 完全一致。
- `TRANSFER_IN` 不增加 `earnedAmount` 或 `earningBalance`。
- 本金永久留在订单中。
- 订单到期不返还本金。
- 不存在本金转出、退款、赎回或回收流程。

## 完成工作任务

### 可执行条件

- 订单属于当前 Customer。
- 当前 UTC 时间位于 `[startTime, endTime)`。
- 当前 UTC Work Date 尚未为该订单成功完成工作。
- Product 当前是否禁用不影响已有订单工作。
- `completeWork` 不验证 Customer Payment Password。

### 每日语义

- 每个订单每个 UTC Work Date 最多成功一次。
- 判断依据是服务端当前 UTC 日期，不是 Customer 本地时区，也不是滚动 24 小时窗口。
- 错过的 UTC 日期不可补做。
- `completedDays` 只统计实际成功次数，不统计已经过的自然日。
- 同一日期重复调用返回稳定业务错误“今日工作任务已完成”。

### 收益计算

```text
calculated = round(
    order.amount * product.dailyEarningRate / 100,
    2,
    HALF_UP
)

dailyEarning = max(0.01, calculated)
```

- 每次成功完成工作至少获得 `0.01 NGN`。
- Product 保存时不因原始计算结果会舍入为 `0.00` 而拒绝；最低值在完成工作时应用。
- `EARNING` 只增加订单收益，不直接增加 Customer 可用余额，也不写 Customer Balance Ledger。

### 原子效果

每次成功 `completeWork` 在一个数据库事务内：

1. `completedDays += 1`。
2. `earnedAmount += dailyEarning`。
3. `earningBalance += dailyEarning`。
4. `lastEarning = dailyEarning`。
5. `lastEarningDate = 当前 UTC Work Date`。
6. 创建一条 `EARNING` Customer Earning Product Ledger Entry。

使用流水唯一约束 `(orderId, type, workDate)` 作为并发兜底。只有 `EARNING` 的 `workDate` 非空；`TRANSFER_IN` 和 `TRANSFER_OUT` 为 `null`。并发唯一冲突转换为同一个“今日工作任务已完成”业务错误。

## 收益转出

### 输入与条件

- 请求包含订单标识、Customer Payment Password 和转出 `amount`。
- 订单必须属于当前 Customer。
- `amount` 为 `0.01..earningBalance`，最多两位小数。
- 不允许零金额、负数或超出收益余额的金额。
- 支持部分转出，同一订单可以多次转出。
- 订单到期后仍可转出剩余收益。
- Product 禁用不影响转出。

### 原子效果

每次成功 `transferOut` 在一个数据库事务内：

1. 验证 Customer Payment Password。
2. 以 `earningBalance >= amount` 的条件更新扣减订单收益余额。
3. 增加 Customer 可用余额。
4. 创建一条 `TRANSFER_OUT` Customer Earning Product Ledger Entry。
5. 创建一条 Customer Balance Ledger 收入记录：
   - `type = PRODUCT_EARNING_TRANSFER`
   - `direction = INCOME`
   - `businessReference` 指向对应的 `TRANSFER_OUT` 产品流水 ID。

订单余额、Customer 余额和两条流水必须全部成功或全部回滚。

### 重复请求

- `transferOut` 不接收幂等标识。
- 每次请求都代表新的部分转出尝试。
- 网络重试或重复点击在剩余 `earningBalance` 足够时会再次成功。
- 剩余余额不足时失败且不产生部分效果。
- 数据库条件更新负责防止并发超转。

## 订单状态与到期

- `endTime` 是到期的唯一权威事实。
- 当前 UTC 时间早于 `endTime` 时，API 返回 `IN_PROGRESS`。
- 当前 UTC 时间等于或晚于 `endTime` 时，API 返回 `EXPIRED`。
- `status` 不持久化，不需要定时任务批量更新订单。
- 查询、购买和 `completeWork` 均按当前时间实时派生状态。
- 到期不会自动返还本金、自动转出收益或修改累计字段。

## 查询响应

Product、订单和流水查询返回当前 Product 基础信息：

```text
categoryId
categoryName
categoryCode
name
image
periodDays
amount
dailyEarningRate
level
status
```

- 订单和流水不保存完整 Product 快照。
- 查询通过 `productId` 关联 Product，再通过 `categoryId` 关联 Product Category。
- Product `name`、`image` 或 `status` 修改后，历史订单和流水查询显示最新值。
- Product Category `name` 修改后，历史查询显示最新名称。
- Product 的经济字段在首次使用后冻结，因此动态关联不会改变历史金额、周期或收益率语义。
- Customer 查询只能访问自己的订单和流水；Admin 跨 Customer 查询能力的筛选与权限在下一阶段设计。
- Product 默认按 Product Category 分组，并在每个分类内按 `level` 升序；分类之间的排序规则在下一阶段设计。

## 财务恒等式

对每个订单始终满足：

```text
earnedAmount >= 0
earningBalance >= 0
earnedAmount - earningBalance = 累计已转出收益
```

- `earnedAmount` 只因 `EARNING` 增加。
- `earningBalance` 因 `EARNING` 增加，因 `TRANSFER_OUT` 减少。
- `TRANSFER_IN` 只记录本金进入订单，不参与收益累计。
- 所有 Platform Currency 金额固定两位小数，计算使用 `HALF_UP`。
- 现有 `decimal(19,2)` Customer 余额和 Customer Balance Ledger 精度覆盖当前 Product 上限；订单累计金额字段使用同等可覆盖范围的精确十进制类型。

## 支付密码与 Customer 状态

- `purchase` 和 `transferOut` 是受保护资金操作，必须验证共享 Customer Payment Password。
- 错误次数和锁定复用现有 Customer 范围内的连续失败计数与 30 分钟锁定规则。
- 验证失败不创建订单，不改变余额，不写任何流水。
- `completeWork` 不验证支付密码。
- 现有 Customer Account Status 规则继续适用：Disabled Customer 不能发起购买、完成工作或收益转出。

## 不可变性与不支持范围

- 成功购买后的订单不可取消、不可删除。
- Customer 和 Admin 均不能人工修改订单的资金、累计、工作次数或时间字段。
- Customer Earning Product Ledger Entries 不可修改、不可删除。
- 对应 Customer Balance Ledger Entries 继续遵守现有追加且不可变规则。
- 当前范围不提供撤销、冲正、退款、作废或收益调整流程。
- 异常修正只能通过受审计的数据修复执行，不提供 Product API。

## 稳定业务错误

至少包含以下业务错误语义：

| 场景 | 响应语义 |
| --- | --- |
| 删除已使用 Product | 已被使用，无法删除 |
| 修改已使用 Product 的冻结字段 | 已被使用，无法修改 |
| 修改被 Product 引用的 Product Category Code | 已被使用，无法修改 |
| 删除被 Product 引用的 Product Category | 已被使用，无法删除 |
| 同一 Customer 重复购买进行中 Product | 该产品已有进行中订单 |
| 同一订单同一 UTC 日期重复工作 | 今日工作任务已完成 |
| Customer 可用余额不足 | 余额不足 |
| 转出金额超过收益余额 | 收益余额不足 |

具体 Message Key 和多语言文案在实现阶段按现有应用边界定义。

## 原始口述的已确认修正

- 原始“标识”属于 Product Category，规范为 Product Category Code；Product 自身没有 `code`。
- 原始“已使用后 Product name 不可修改”已被后续确认覆盖：已使用 Product 的 `name` 和 `image` 可以修改。
- 原始流水类型 `1 收益、2 转出` 已修正为 `1 EARNING、2 TRANSFER_IN、3 TRANSFER_OUT`。
- 原始订单状态字段已修正为由 `endTime` 实时派生，不持久化。
- 不保存完整 Product 快照；查询返回当前 Product 和 Product Category 信息。
- 原始 `period` 字段规范为 `periodDays`。
- 原始 `completeDailyWork` 候选名已修正为 `completeWork`。

## 下一阶段待设计项

以下事项不改变已确认核心业务规则，进入实现规划或接口设计阶段处理：

- Admin 与 Customer API 路径、请求/响应 DTO 结构。
- 分页、筛选、排序和导出能力。
- Admin 菜单、角色、权限资源与操作按钮。
- Mobile 页面交互、加载态、空状态和多语言文案。
- 数据库表名、索引名、外键名和部署 SQL 编排。
- 具体服务、DAO、枚举和测试文件组织。
