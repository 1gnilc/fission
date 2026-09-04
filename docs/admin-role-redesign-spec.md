# Admin 能力型角色重组 Spec

## 1. 文档状态

- 状态：Q1-Q16 已确认并冻结，实施完成；未执行开发库或生产库持久迁移，未推送或创建 PR
- Issue：[GitHub Issue #54](https://github.com/1gnilc/fission/issues/54)
- 数据库基线：2026-09-04 只读采集的当前线上版本生产等价副本 `qint_0903_1`
- 当前基线复核：18 个 active Role，其中 17 个 built-in，另 1 个是已知的非 built-in legacy `payment-channel:viewer`；普通运营 Custom Role 为 0，11 个 legacy Role active，上一版 action-style Role 为 0，残留 migration procedure 为 0
- 目标：以 Administration Module 为默认颗粒度重组 Admin 内置角色目录，使后台用户通过少量可组合、可独立撤销的 Management Role 获得权限
- 本文整体取代上一版围绕 `system:administrator`、`business:administrator`、`operations:administrator`、`business:operator` 的设计

用户于 2026-09-04 否决了已经实施但尚未执行持久迁移的 92 Role 目录，并通过 Q1-Q16 确认并冻结新的模块级角色边界、命名和迁移原则。角色设计树保存在 [`docs/role/admin-management-role-design-tree.md`](role/admin-management-role-design-tree.md)，后续新增 Admin 接口或功能必须先按该树完成归类。实施已按本 Spec 替换旧 92 Role SQL、测试和外部制品；数据库迁移仍须按第 12 节受控执行。

### 1.1 颗粒度重审第一轮结论

已确认以下设计方向：

- 内置 Management Role 从独立 Administration Module 开始，不再从单个 HTTP 操作开始；
- 客户管理拆为客户账户管理、客户余额与收益管理、客户推荐管理和客户提现账户管理；
- 客户充值拆为客户充值查看和客户充值处理；
- 客户提现拆为客户提现审核和客户提现执行；
- 支付基础配置拆为支付通道管理、支付银行管理、充值金额管理和提现金额管理；
- 业务设置拆为客户运营设置、资金规则设置、推荐规则设置和设置日志查看；
- Banner、News、Announcement 和 About Us 各采用一个完整内容管理角色，不拆维护、启停或删除角色；
- Product Category 和 Product 各采用一个完整管理角色；
- RBAC、国际化配置、托管图片、运营统计、支付交易诊断和客户账本各采用一个角色；
- 内置 Role 只承载常用模块和已确认的职责隔离；环境特有的只读、禁止删除等组合由 Custom Role 承载。

Q15-A 已确认第 6 节 30 个 built-in Role 的 code、name 和精确 grant 矩阵。

### 1.2 颗粒度重审第二轮结论

已确认以下角色组成规则：

- 每个内置 Role 必须可以被单独分配并完成其命名职责，直接物化所需页面、查询、Button Menu 和有界的跨资源只读依赖；
- 跨资源只读依赖不得附带被依赖资源的管理页面或写 Permission；
- “客户充值处理”和“客户提现执行”同时包含支付交易数据、Provider Callback Log 与 Callback Payload 诊断能力；独立的“支付交易诊断查看”Role 仍保留；
- 新 Role 中文名称按能力使用“查看、管理、处理、审核、执行”，新 code 使用 `view`、`manage`、`process`、`review`、`execute` 等动作词，不使用表示持有者的 `manager`、`viewer`、`operator`；为兼容而保留的既有 Role code 不改名；
- 第一轮暂称的“客户资金管理”改为“客户余额与收益管理”，避免与充值、提现等资金流程混淆；
- 每个内置 Role 的 Permission/Menu 是版本化精确 allowlist；未来新增 Target 必须经过评审后显式加入，不得按 URL 前缀或读写类型自动扩权。

当前 UI 事实已确定 `POST:/deposit-admin/query-order/{transactionNo}` 只存在于充值完成弹窗，且弹窗入口由现有完成操作 access code 控制。因此它必须归“客户充值处理”，不能独立归入“客户充值查看”，也不为它新增 access code。

### 1.3 颗粒度重审第三轮结论

旧 `business-setting:manager` 的部分持有者只有推荐层级设置权限，而新的 built-in“推荐规则设置管理”同时包含推荐层级和推荐等级。为避免通过模块合并静默扩权，迁移创建一个共享、非 built-in 的 Custom Role：

- code：`setting:referral-level:manage`；
- name：`推荐层级设置管理`；
- Permission：`POST:/setting/referral-level`、`POST:/setting/referral-level/update`；
- Menu：`System`、`ReferralLevelSetting`、`ReferralLevelSettingUpdate`。

迁移按每个 RBAC Subject 在迁移前的 Effective Permission/Menu 集合判断应分配 built-in“推荐规则设置管理”还是该 Custom Role，不读取用户名。该 Custom Role 在迁移后成为运营方维护的数据，后续重复初始化不得重写其元数据、grants 或 assignments。

Q10 已确认的角色自包含规则会使部分原 `customer:manager` 或 `withdrawal:manager` 持有者新增 `POST:/payment-bank/list`。这是客户提现账户管理和客户提现执行完整可用所必需的唯一允许 Effective Permission 增量；它不得附带 Payment Bank 页面 Menu 或写 Permission。除此以外，任何新增或丢失的 Effective Permission/Menu 都必须使迁移失败并回滚。

### 1.4 实施结果

- current-schema 目录精确同步 30 个 built-in Role、207 条 Role-Permission 和 153 条 Role-Menu；
- 一次性 migration 按 RBAC Subject 的完整 Effective Access 投影目标 assignments，创建第 1.3 节唯一 Custom Role，并对不可表达组合在首个持久写入前 fail closed；
- Schema、Migration、Authorization 定向测试分别为 8/8、4/4、11/11，通过角色调整的业务 API 测试为 54/54；
- `pnpm lint` 和完整 `pnpm test` 通过，其中 Workspace 为 125 files / 853 tests，Mobile 为 48 / 186，Server fast 为 680；
- 完整 Server `mvn verify` 通过，其中 `gnilc-auth-rbac` 集成为 72/72、`fission-core` 集成为 312/312、Bootstrap Application Context 为 2/2；既有 E2E 环境用例按原条件跳过；
- 原始 `00_admin_capability_roles.sql` 通过只读单事务流式克隆 `qint_0903_1` 到隔离 MySQL 8.0.37 完整演练：源库迁移前后均为 18 active Role；副本迁移后为 31 active Role（30 built-in、1 Custom）、203P/153M、Custom 绑定 2 个 Subject、0 active Legacy Role、0 inactive-target binding、0 migration procedure；Issue #59 的 `01_ever_deposited_statistics.sql` 随后把当前目录扩展为 207P/153M；
- 原始 `00_admin_capability_roles.sql` SHA-256：`203f0bd2f4344ddf98e626980e856f7f85bee6a3acd65654cb46a03059932844`；
- 发布 ZIP SHA-256：`ffdfef74b83b5e0cfbcd613f800b3a1a330fd60984a6beebffb45616029d8ac6`。

## 2. 已确认的问题

上一版虽然允许一个后台用户拥有多个角色，但仍从现有后台用户和岗位出发，把多个业务域的权限合并为“系统管理”“业务管理”“运营管理”“业务操作”等大角色。因此：

- 后台用户仍被固定岗位角色描述；
- 一个权限变化会迫使后台用户整体更换大角色；
- 无法只撤销“客户修改”而保留“客户查看”和其他业务能力；
- 迁移 SQL 根据固定用户名重新绑定角色，后台中的授权调整会被后续部署覆盖；
- 角色名称不含“员”并不能解决角色仍是岗位包的问题。

正确边界是：后台用户是身份，角色是权限集合。现有三个 `qi*` 后台用户是迁移数据，不是角色目录的建模依据。

## 3. 目标模型

### 3.1 Admin User

Admin User 是可登录 Admin 的后台用户身份。用户名、昵称、状态和历史职责不得参与角色定义。

### 3.2 Baseline Role

- `admin` 是每个 Admin User 必须保留的技术基线角色。
- 它只提供登录后的基础外壳、当前用户自助能力和基础资源访问。
- 它不表示超级管理员、业务管理员、运营岗位或任何业务职责。
- `customer` 继续作为 Customer 身份的技术基线角色，本次不调整其授权。

### 3.3 Management Role

Management Role（亦称能力型角色）是一个可独立授予、可独立撤销的 Administration Module，或者一个已明确确认需要职责隔离的模块子集。内置目录不得再为每个查看、创建、修改、启停或删除动作机械创建 Role。

能力型角色描述“允许做什么”，不描述“谁来做”或“这个人是什么岗位”。

“能力型角色”是本文对现有领域术语 Management Role 的设计限定，不是新的授权实体。本次设计已同步更新 `apps/admin/CONTEXT.md` 的角色词汇，但不修改 Admin 运行时代码。

### 3.4 Custom Role

现有 Custom Role 继续由运营人员通过原有 Role 管理页面创建和维护。Custom Role 承载某一环境中特有、但仍具有明确业务含义的权限组合，例如没有进入通用内置目录的只读或禁止删除变体。

不得自动创建按用户名、昵称或历史权限签名命名的 Custom Role。

### 3.5 关系与有效权限

继续使用现有关系：

```text
Admin User -> RBAC Subject -> 1..N Role -> Permission + Menu
```

- 每个 Admin User 至少拥有 mandatory `admin`，并可拥有 0..N 个 Management Role 或 Custom Role；
- 一个 Role 可以分配给多个 Admin User；
- 有效 Permission 和 Menu 继续采用现有并集语义；
- 从一个 Admin User 解除一个 Role，不修改 Role 本身，也不影响该 Role 的其他持有者；
- 不新增 User-Permission 直接关系、Deny、Role 继承、Grant Bundle 或新授权表。

## 4. 本轮范围

### 4.1 包含

- 重新规划 Admin 内置 Management Role 目录；
- 精确维护每个内置 Management Role 的 Permission 和 Menu 集合；
- 以旧 Role code 限定候选模块，并按每个 RBAC Subject 的迁移前 Effective Access 投影新 Management Role；
- 停止通过部署 SQL 覆盖普通 Admin User 的业务角色绑定；
- 保留现有 Custom Role、Custom Role grants 和普通用户角色绑定；
- 为当前数据库基线提供一次性增量迁移；
- 更新空库初始化 SQL、Schema 测试、迁移测试、授权验收测试和部署说明。

### 4.2 明确不包含

- 不修改 `apps/admin` 下的生产代码；
- 不修改现有 Admin Role、Role-Permission、Role-Menu、Admin Role Assignment 页面及交互；
- 不修改 `gnilc-auth` 的 Controller、Service、缓存或授权运行时；
- 不修改业务 Controller、Service、DTO 或既有 HTTP 接口；
- 不新增用于选项查询的窄接口；
- 不新增或拆分 Button Menu access code；
- 不新增数据库表、字段或 Role inheritance；
- 不把权限判断写入业务代码；
- 不新增用户直接绑定 Permission 的路径；
- 不拆分共用的修改、启停或 upsert 接口；
- 不在本轮重构 Role 保存的事务边界、复制、预览或删除策略。

本轮实施的应用源代码差异必须为空；允许变化的生产资产仅限部署 SQL、一次性 migration、测试和文档。

## 5. 角色设计规则

### 5.1 禁止岗位型角色

不得创建或保留以下类型的角色：

- 系统管理员、业务管理员、财务管理员、运营管理员、业务操作等岗位包；
- 跨 Customer、Finance、Content、Market、Setting 等无关业务域的总权限角色；
- 以 `qi*` 用户、昵称或人员身份命名的角色；
- `migration:access-snapshot:*` 一类历史权限快照角色。

`administrator`、`operator` 等岗位语义不得出现在新 Role code 中。中文 Role name 不得包含“员”。

### 5.2 模块优先的角色边界

内置 Role 先以一个可独立授权的业务资源或完整工作流为边界：

- 页面可以证明模块边界，但页面、按钮或接口数量本身不决定 Role 数量；
- 一个模块 Role 默认包含完整使用该模块所需的 Menu、查询和现有业务操作；
- 只有已经确认存在长期、可独立授予和撤销的职责隔离时，才把模块拆成少数子角色；
- 环境特有的只读、禁止删除或其他非常用组合使用 Custom Role，不扩张通用内置目录；
- 每个内置 Role 的 grants 是版本化精确 allowlist，未来 Target 必须显式评审后加入；
- 同一修改接口同时修改普通字段和状态时，整个接口属于“修改”角色；
- 同一 access code 当前控制多个操作时，本次将这些操作放在同一个角色中；
- 没有独立 access code 的当前可见操作必须并入所在模块或已确认的职责子集，避免按钮可见但请求必然返回 403；
- 不为了得到更细角色而修改或拆分业务接口。

因此本轮明确采用以下现状边界：

| 当前边界 | 本轮角色处理 |
| --- | --- |
| Customer Detail 和 Team 操作没有独立 Button access code | 第 6.2 节四个 Customer Role 均自包含列表、详情和团队查询 |
| Payment Channel 的 Mch Balance Query 没有独立 Button access code | 与列表、详情、创建和修改共同归 `finance:payment-channel:manage` |
| I18n Create 和 Update 共用 `system:i18n-message:save` | 共同归兼容保留的 `i18n:manager` |
| Deposit Completion Drawer 中的 Provider Order Query 没有独立 access code | 与完成和诊断证据共同归 `finance:deposit:process` |
| Withdrawal Initiate 和 Retry 共用 `finance:withdrawal:transfer` | 与通道查询、订单查询、人工确认和终止共同归 `finance:withdrawal:execute` |
| Payment Bank update 同时修改名称、Provider Bank Codes 和 enabled | 全部归 `finance:payment-bank:manage` |
| Payment Channel update 同时修改配置、Secret、priority 和 enabled | 全部归 `finance:payment-channel:manage` |
| Product update 同时修改资料、经济参数和 status | 全部归 `market:product:manage` |
| Customer status update 同时支持启用和禁用 | 全部归 `customer:account:manage` |
| Withdrawal Account save 同时支持首次创建和替换 | 全部归 `customer:withdrawal-account:manage` |

### 5.3 Module Role 与职责子角色

- Module Role 必须直接拥有独立使用该模块所需的全部 Permission 和 Menu；运行时不存在 Role 继承。
- 已确认的职责子角色必须各自物化完成职责所需的查询 Permission、页面 Menu 和 Button Menu，不能要求通过另一个 Role 才能完成其命名职责。
- 跨模块依赖只物化完成当前职责所需的只读 Permission，不授予被依赖模块的页面 Menu 或写 Permission。
- 多个角色仍通过现有并集语义组合，不建立父子关系。
- 不再要求每个资源机械创建 View Role，也不创建按单一 Action 命名的通用内置 Role。

### 5.4 菜单闭包

- 每个 Page Menu 必须同时授予其全部 Catalog 祖先；
- Module Role 和职责子角色必须包含页面祖先、Page Menu 和完成其职责所需的 Button Menu；
- 不得因为选择 Page Menu 自动授予其他 Button Menu；
- 本轮只使用当前线上版本已存在的 Menu，不新增 Menu 或 access code。

## 6. 权威角色目录

Q15-A 确认以下目录。全部 30 个 Role 均为 `built_in=1`，包括 2 个技术 Baseline Role 和 28 个 Admin Management Role。新建 Role 的 remark 统一为 `<中文名称>能力`；保留 Role 沿用本节明确的 remark。

每个 Role 直接持有下列完整 grants，不存在 Role 继承或运行时 grant 展开。目录合计 207 条 Role-Permission 关系和 153 条 Role-Menu 关系；重复的自包含依赖按不同 Role 的独立关系分别计数。

| 分组           | Role 数 | Permission 关系 | Menu 关系 |
| -------------- | ------: | --------------: | --------: |
| Baseline       |       2 |              39 |         2 |
| Customer       |       4 |              28 |        18 |
| Finance        |       9 |              55 |        49 |
| Setting        |       4 |              15 |        20 |
| Content        |       4 |              23 |        25 |
| Market         |       2 |               9 |        10 |
| 保留的有界角色 |       5 |              38 |        29 |
| 合计           |      30 |             207 |       153 |

### 6.1 Baseline Roles

#### `admin` / Admin 基础访问（9P / 2M）

- remark：`Admin User 基础访问`
- Permission：`GET:/sys/admin/menu/access-codes`；`GET:/sys/admin/menu/routes`；`GET:/sys/admin/role-codes`；`GET:/sys/admin/user-info`；`POST:/image/finalize`；`POST:/image/presign`；`POST:/sys/admin/password/update`；`POST:/sys/admin/user-info/update`；`POST:/sys/i18n-message/bundle/{category}`
- Menu：`Dashboard`；`Profile`

#### `customer` / 客户基础访问（30P / 0M）

- remark：`Customer 基础访问`
- Permission：`GET:/customer/user-info`；`POST:/customer-ledger/page`；`POST:/customer/password/update`；`POST:/customer/payment-password/update`；`POST:/customer/profile/update`；`POST:/deposit/catalog`；`POST:/deposit/continue/{transactionNo}`；`POST:/deposit/info/{transactionNo}`；`POST:/deposit/initiate`；`POST:/deposit/page`；`POST:/image/finalize`；`POST:/image/presign`；`POST:/market/ledger/page`；`POST:/market/order/complete-work`；`POST:/market/order/page`；`POST:/market/order/purchase`；`POST:/market/order/transfer-out`；`POST:/market/product/summary`；`POST:/market/work/config`；`POST:/payment-bank/enabled/page`；`POST:/referral-level/rates`；`POST:/referral-tier/rules`；`POST:/team-customer/overview`；`POST:/team-customer/page`；`POST:/withdrawal-account/bind`；`POST:/withdrawal-account/query`；`POST:/withdrawal/config`；`POST:/withdrawal/info/{id}`；`POST:/withdrawal/page`；`POST:/withdrawal/submit`
- Menu：无

### 6.2 Customer Management Roles

#### `customer:account:manage` / 客户账户管理（8P / 6M）

- 职责：查询客户列表、详情和团队，并管理登录密码、支付密码、账户状态及真实客户分类；不包含客户提现账户。
- Permission：`GET:/customer/info/{id}`；`GET:/customer/team-info/{id}`；`POST:/customer/page`；`POST:/customer/team/page`；`POST:/customer/password/replace`；`POST:/customer/payment-password/reset`；`POST:/customer/status/update`；`POST:/customer/real-customer/update`
- Menu：`Customer`；`CustomerList`；`CustomerReplacePassword`；`CustomerResetPaymentPassword`；`CustomerUpdateStatus`；`CustomerUpdateRealCustomer`

#### `customer:balance-and-earning:manage` / 客户余额与收益管理（7P / 5M）

- 职责：查询客户，并执行余额增加、余额扣减和客户每日收益率调整。
- Permission：`GET:/customer/info/{id}`；`GET:/customer/team-info/{id}`；`POST:/customer/page`；`POST:/customer/team/page`；`POST:/customer/balance/add`；`POST:/customer/balance/deduct`；`POST:/customer/daily-earning-rate/update`
- Menu：`Customer`；`CustomerList`；`CustomerBalanceAdd`；`CustomerBalanceDeduct`；`CustomerDailyEarningRate`

#### `customer:referral:manage` / 客户推荐管理（6P / 4M）

- 职责：查询客户，并管理客户推荐等级及自动升级设置。
- Permission：`GET:/customer/info/{id}`；`GET:/customer/team-info/{id}`；`POST:/customer/page`；`POST:/customer/team/page`；`POST:/customer-referral-tier/update/{customerId}`；`POST:/customer-referral-tier/automatic/{customerId}`
- Menu：`Customer`；`CustomerList`；`CustomerReferralTierUpdate`；`CustomerReferralTierAutomatic`

#### `customer:withdrawal-account:manage` / 客户提现账户管理（7P / 3M）

- 职责：查询客户提现账户并保存或替换账户，仅读取选择所需的 Payment Bank 和 Provider Bank Code 数据。
- Permission：`GET:/customer/info/{id}`；`GET:/customer/team-info/{id}`；`POST:/customer/page`；`POST:/customer/team/page`；`POST:/customer/withdrawal-account/save`；`POST:/customer/withdrawal-account/{customerId}`；`POST:/payment-bank/list`
- Menu：`Customer`；`CustomerList`；`CustomerWithdrawalAccount`

`customer:withdrawal-account:manage` 不包含 `PaymentBank` 页面 Menu、Payment Bank 写 Permission 或其他 Customer 管理按钮。

### 6.3 Finance Management Roles

#### `finance:deposit:view` / 客户充值查看（3P / 2M）

- 职责：查看客户充值列表与详情，不包含人工完成、Provider Order Query 或诊断载荷。
- Permission：`POST:/deposit-admin/info/{transactionNo}`；`POST:/deposit-admin/page`；`POST:/payment-channel/list`
- Menu：`Customer`；`Deposit`

#### `finance:deposit:process` / 客户充值处理（8P / 6M）

- 职责：查看并人工完成客户充值、查询 Provider Order，并查看其支付交易数据与回调诊断证据。
- Permission：`POST:/deposit-admin/complete/{transactionNo}`；`POST:/deposit-admin/info/{transactionNo}`；`POST:/deposit-admin/page`；`POST:/deposit-admin/query-order/{transactionNo}`；`POST:/payment-channel/list`；`POST:/payment-transaction/data/{id}`；`POST:/provider-callback-log/page`；`POST:/provider-callback-log/payload/{id}`
- Menu：`Customer`；`Deposit`；`DepositComplete`；`PaymentTransactionData`；`ProviderCallbackLog`；`ProviderCallbackPayload`

#### `finance:withdrawal:review` / 客户提现审核（6P / 5M）

- 职责：查看客户提现并执行批准、驳回和内部备注管理。
- Permission：`POST:/withdrawal-admin/approve/{id}`；`POST:/withdrawal-admin/info/{id}`；`POST:/withdrawal-admin/page`；`POST:/withdrawal-admin/pending-count`；`POST:/withdrawal-admin/reject/{id}`；`POST:/withdrawal-admin/remark/{id}`
- Menu：`Customer`；`Withdrawal`；`WithdrawalApprove`；`WithdrawalReject`；`WithdrawalRemark`

#### `finance:withdrawal:execute` / 客户提现执行（16P / 11M）

- 职责：查看并执行收款信息修改、发起或重试转账、Provider Order Query、人工结果确认和终止，并查看支付诊断证据。
- Permission：`POST:/withdrawal-admin/info/{id}`；`POST:/withdrawal-admin/initiate-transfer/{id}`；`POST:/withdrawal-admin/page`；`POST:/withdrawal-admin/pending-count`；`POST:/withdrawal-admin/query-transfer-order/{transactionNo}`；`POST:/withdrawal-admin/retry-transfer/{id}`；`POST:/withdrawal-admin/transfer-channels/{id}`；`POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}`；`POST:/withdrawal-admin/confirm-transfer-succeeded/{id}`；`POST:/withdrawal-admin/confirm-transfer-failed/{id}`；`POST:/payment-bank/list`；`POST:/withdrawal-admin/recipient/{id}`；`POST:/withdrawal-admin/terminate-transfer/{id}`；`POST:/payment-transaction/data/{id}`；`POST:/provider-callback-log/page`；`POST:/provider-callback-log/payload/{id}`
- Menu：`Customer`；`Withdrawal`；`WithdrawalTransfer`；`WithdrawalTransferAcknowledged`；`WithdrawalTransferSucceeded`；`WithdrawalTransferFailed`；`WithdrawalRecipient`；`WithdrawalTerminate`；`PaymentTransactionData`；`ProviderCallbackLog`；`ProviderCallbackPayload`

#### `finance:payment-channel:manage` / 支付通道管理（5P / 4M）

- Permission：`POST:/payment-channel/info/{id}`；`POST:/payment-channel/list`；`POST:/payment-channel/query-mch-balance/{id}`；`POST:/payment-channel/create`；`POST:/payment-channel/update/{id}`
- Menu：`Finance`；`PaymentChannel`；`PaymentChannelCreate`；`PaymentChannelUpdate`

#### `finance:payment-bank:manage` / 支付银行管理（5P / 5M）

- Permission：`POST:/payment-bank/list`；`POST:/payment-bank/page`；`POST:/payment-bank/create`；`POST:/payment-bank/update/{id}`；`POST:/payment-bank/import`
- Menu：`Finance`；`PaymentBank`；`PaymentBankCreate`；`PaymentBankUpdate`；`PaymentBankImport`

#### `finance:deposit-amount:manage` / 充值金额管理（4P / 5M）

- Permission：`POST:/deposit-amount-option/list`；`POST:/deposit-amount-option/create`；`POST:/deposit-amount-option/update/{optionId}`；`POST:/deposit-amount-option/remove/{optionId}`
- Menu：`Finance`；`DepositAmount`；`DepositAmountCreate`；`DepositAmountUpdate`；`DepositAmountRemove`

#### `finance:withdrawal-amount:manage` / 提现金额管理（4P / 5M）

- Permission：`POST:/withdrawal-amount-option/list`；`POST:/withdrawal-amount-option/create`；`POST:/withdrawal-amount-option/update/{optionId}`；`POST:/withdrawal-amount-option/remove/{optionId}`
- Menu：`Finance`；`WithdrawalAmount`；`WithdrawalAmountCreate`；`WithdrawalAmountUpdate`；`WithdrawalAmountRemove`

#### `finance:payment-transaction-diagnostics:view` / 支付交易诊断查看（4P / 6M）

- 职责：查看支付交易摘要、请求与响应数据、Provider Callback Log 和 Callback Payload。
- Permission：`POST:/payment-transaction/data/{id}`；`POST:/payment-transaction/page`；`POST:/provider-callback-log/page`；`POST:/provider-callback-log/payload/{id}`
- Menu：`Customer`；`Finance`；`PaymentTransaction`；`PaymentTransactionData`；`ProviderCallbackLog`；`ProviderCallbackPayload`

`finance:deposit:process` 和 `finance:withdrawal:execute` 中的诊断 grants 不包含 `POST:/payment-transaction/page`、`Finance` 或 `PaymentTransaction`，不会开放支付交易列表。其 `Customer` Menu 是共享诊断按钮的祖先闭包。

### 6.4 Setting Management Roles

#### `setting:customer-operations:manage` / 客户运营设置管理（6P / 7M）

- Permission：`POST:/setting/reg`；`POST:/setting/reg/update`；`POST:/setting/work`；`POST:/setting/work/update`；`POST:/setting/customer-support/query`；`POST:/setting/customer-support/update`
- Menu：`System`；`RegSetting`；`RegSettingUpdate`；`WorkSetting`；`WorkSettingUpdate`；`CustomerSupportSetting`；`CustomerSupportSettingUpdate`

#### `setting:payment-withdrawal:manage` / 资金规则设置管理（4P / 5M）

- Permission：`POST:/setting/payment`；`POST:/setting/payment/update`；`POST:/setting/withdrawal`；`POST:/setting/withdrawal/update`
- Menu：`System`；`PaymentSetting`；`PaymentSettingUpdate`；`WithdrawalSetting`；`WithdrawalSettingUpdate`

#### `setting:referral-rules:manage` / 推荐规则设置管理（4P / 6M）

- Permission：`POST:/setting/referral-level`；`POST:/setting/referral-level/update`；`POST:/referral-tier/rules`；`POST:/referral-tier/update`
- Menu：`System`；`ReferralLevelSetting`；`ReferralLevelSettingUpdate`；`Finance`；`ReferralTier`；`ReferralTierUpdate`

#### `setting:log:view` / 设置日志查看（1P / 2M）

- Permission：`POST:/setting/log/page`
- Menu：`System`；`SettingLog`

### 6.5 Content Management Roles

#### `content:banner:manage` / Banner 管理（6P / 7M）

- Permission：`POST:/banner/page`；`POST:/banner/create`；`POST:/banner/update/{id}`；`POST:/banner/enable/{id}`；`POST:/banner/disable/{id}`；`POST:/banner/remove/{id}`
- Menu：`Content`；`Banner`；`BannerCreate`；`BannerUpdate`；`BannerEnable`；`BannerDisable`；`BannerRemove`

#### `content:news:manage` / News 管理（7P / 8M）

- Permission：`POST:/news/page`；`POST:/news/create`；`POST:/news/update/{id}`；`POST:/news/enable/{id}`；`POST:/news/disable/{id}`；`POST:/news/view-count/{id}`；`POST:/news/remove/{id}`
- Menu：`Content`；`News`；`NewsCreate`；`NewsUpdate`；`NewsEnable`；`NewsDisable`；`NewsViewCount`；`NewsRemove`

#### `content:announcement:manage` / Announcement 管理（8P / 7M）

- Permission：`POST:/announcement/page`；`POST:/announcement/create`；`POST:/announcement/recipient/search`；`POST:/announcement/info/{id}`；`POST:/announcement/update/{id}`；`POST:/announcement/enable/{id}`；`POST:/announcement/disable/{id}`；`POST:/announcement/remove/{id}`
- Menu：`Content`；`Announcement`；`AnnouncementCreate`；`AnnouncementUpdate`；`AnnouncementEnable`；`AnnouncementDisable`；`AnnouncementRemove`

#### `content:about-us:manage` / About Us 管理（2P / 3M）

- Permission：`POST:/about-us/info`；`POST:/about-us/update`
- Menu：`Content`；`AboutUs`；`AboutUsUpdate`

### 6.6 Market Management Roles

#### `market:category:manage` / Product Category 管理（4P / 5M）

- Permission：`POST:/market/category/list`；`POST:/market/category/create`；`POST:/market/category/update`；`POST:/market/category/remove/{id}`
- Menu：`MarketManagement`；`ProductCategory`；`ProductCategoryCreate`；`ProductCategoryUpdate`；`ProductCategoryRemove`

#### `market:product:manage` / Product 管理（5P / 5M）

- Permission：`POST:/market/product/page`；`POST:/market/category/list`；`POST:/market/product/create`；`POST:/market/product/update`；`POST:/market/product/remove/{id}`
- Menu：`MarketManagement`；`Product`；`ProductCreate`；`ProductUpdate`；`ProductRemove`

`market:product:manage` 的 `POST:/market/category/list` 只提供 Product 表单选项，不授予 `ProductCategory` 页面 Menu 或 Category 写 Permission。Product status 由现有 update 接口统一管理。

### 6.7 保留的有界 Management Roles

#### `rbac:manager` / RBAC 管理（27P / 20M）

- remark：`维护后台用户、角色、权限和菜单`
- Permission：`POST:/authz/menu/create`；`POST:/authz/menu/remove/{id}`；`POST:/authz/menu/tree`；`POST:/authz/menu/update`；`POST:/authz/permission/cache/clear-all`；`POST:/authz/permission/create`；`POST:/authz/permission/list`；`POST:/authz/permission/remove/{id}`；`POST:/authz/permission/update`；`POST:/authz/role-menu/list/{roleId}`；`POST:/authz/role-menu/save`；`POST:/authz/role-permission/list/{roleId}`；`POST:/authz/role-permission/save`；`POST:/authz/role/create`；`POST:/authz/role/list`；`POST:/authz/role/page`；`POST:/authz/role/remove/{id}`；`POST:/authz/role/update`；`POST:/authz/user-role/list/{userId}`；`POST:/authz/user-role/update`；`POST:/sys/admin/create`；`POST:/sys/admin/page`；`POST:/sys/admin/remove/{id}`；`POST:/sys/admin/roles/save`；`POST:/sys/admin/update`；`POST:/sys/i18n-message/save`；`POST:/sys/i18n-message/values/{messageKey}`
- Menu：`System`；`Admin`；`AdminCreate`；`AdminRemove`；`AdminRole`；`AdminUpdate`；`Menu`；`MenuCreate`；`MenuRemove`；`MenuUpdate`；`Permission`；`PermissionCreate`；`PermissionRemove`；`PermissionUpdate`；`Role`；`RoleCreate`；`RoleMenu`；`RolePermission`；`RoleRemove`；`RoleUpdate`

#### `i18n:manager` / 国际化配置管理（6P / 4M）

- remark：`维护动态国际化配置`
- Permission：`POST:/sys/i18n-message/categories`；`POST:/sys/i18n-message/create`；`POST:/sys/i18n-message/page`；`POST:/sys/i18n-message/remove/{messageKey}`；`POST:/sys/i18n-message/save`；`POST:/sys/i18n-message/values/{messageKey}`
- Menu：`System`；`I18nMessage`；`I18nMessageRemove`；`I18nMessageSave`

#### `image:manager` / 托管图片管理（2P / 3M）

- remark：`查看和删除托管图片`
- Permission：`POST:/image/page`；`POST:/image/remove/{id}`
- Menu：`System`；`Image`；`ImageRemove`

#### `statistics:viewer` / 运营统计查看（2P / 0M）

- remark：`查看运营统计数据`
- Permission：`POST:/statistics/overview`；`POST:/statistics/range`
- Menu：无；该角色依赖 mandatory `admin` 的 `Dashboard`，验收以 `admin + statistics:viewer` 为单位。

#### `customer-ledger:viewer` / 客户账本查看（1P / 2M）

- remark：`查看客户余额账本`
- Permission：`POST:/customer-ledger-admin/page`
- Menu：`Finance`；`Ledger`

### 6.8 跨模块只读依赖

以下依赖已经计入上面的精确矩阵，并且不得扩张为被依赖模块的页面或写权限：

| Role | 只读依赖 | 明确不授予 |
| --- | --- | --- |
| `finance:deposit:view`、`finance:deposit:process` | `POST:/payment-channel/list` | `PaymentChannel` 页面及 Payment Channel 写 Permission |
| `customer:withdrawal-account:manage`、`finance:withdrawal:execute` | `POST:/payment-bank/list` | `PaymentBank` 页面及 Payment Bank 写 Permission |
| `market:product:manage` | `POST:/market/category/list` | `ProductCategory` 页面及 Category 写 Permission |

Announcement Recipient Search 是 Announcement 模块内部的有界 Customer 搜索，不构成 Customer Management Role 依赖。

## 7. Legacy Role 候选投影与退役

### 7.1 保留 Role

以下 code、grants 和已有 bindings 保留：

`admin`；`customer`；`rbac:manager`；`i18n:manager`；`image:manager`；`statistics:viewer`；`customer-ledger:viewer`。

### 7.2 待退役 Role 与候选模块

Legacy Role 只限定 Subject 可参与投影的候选模块，不构成逐行 `legacy_role_code -> target_role_code` 替换。迁移必须先计算 Subject 的全部 legacy、Baseline、保留 Role 与 Custom Role 的 Effective Permission/Menu，再从候选模块中选择第 6 节 Role 或第 7.3 节 Custom Role，使前后集合符合第 10.4 节。

| Legacy Role | 候选新 Role |
| --- | --- |
| `setting:manager` | `setting:customer-operations:manage`、`setting:payment-withdrawal:manage`、`setting:referral-rules:manage`、`setting:log:view` |
| `business-setting:manager` | `setting:customer-operations:manage`、`setting:payment-withdrawal:manage`、`setting:referral-rules:manage` 或第 7.3 节 Custom Role、`setting:log:view` |
| `support:manager` | `setting:customer-operations:manage` |
| `customer:manager` | 第 6.2 节全部 4 个 Customer Management Role |
| `finance:manager` | `finance:payment-channel:manage`、`finance:payment-bank:manage`、`finance:deposit-amount:manage`、`finance:withdrawal-amount:manage`、`finance:deposit:process`、`finance:withdrawal:review`、`finance:withdrawal:execute`、`finance:payment-transaction-diagnostics:view`、`customer-ledger:viewer` |
| `deposit:manager`、`deposit:operator` | `finance:deposit:process`；该 Role 已自包含查看能力，不冗余绑定 `finance:deposit:view` |
| `withdrawal:manager` | `finance:withdrawal:review`、`finance:withdrawal:execute` |
| `content:manager` | 第 6.5 节全部 4 个 Content Management Role |
| `market:manager` | 第 6.6 节全部 2 个 Market Management Role |
| `payment-channel:viewer` | 无直接目标；其唯一查询 Permission 必须已由 Subject 的自包含 Deposit Role 保留，否则预检终止 |

当前 18 Role 权威基线中，`payment-channel:viewer` 的 `built_in=0` 是已知历史状态，不把它当作普通运营 Custom Role。

### 7.3 迁移共享 Custom Role

迁移只允许创建以下一个非 built-in Role，且不得进入可重复空库 built-in seed：

#### `setting:referral-level:manage` / 推荐层级设置管理（2P / 3M）

- remark：`推荐层级设置管理能力`
- Permission：`POST:/setting/referral-level`；`POST:/setting/referral-level/update`
- Menu：`System`；`ReferralLevelSetting`；`ReferralLevelSettingUpdate`

迁移仅在 Subject 原来拥有推荐层级设置、但没有推荐等级设置完整能力时绑定该 Role；拥有两组完整能力时使用 built-in `setting:referral-rules:manage`。条件只读取 Effective Access，不读取用户名。迁移后该 Custom Role 归运营方维护，重复初始化不得重写。

### 7.4 退役与禁止项

投影校验通过后，迁移解除以下 11 个 Legacy Role 的 active bindings，并逻辑删除其 grants 和 Role：

`setting:manager`；`business-setting:manager`；`support:manager`；`customer:manager`；`finance:manager`；`deposit:manager`；`deposit:operator`；`withdrawal:manager`；`content:manager`；`market:manager`；`payment-channel:viewer`。

不得创建或保留 `system:administrator`、`business:administrator`、`operations:administrator`、`business:operator`、`migration:access-snapshot:*`，也不得创建上一版 92 Role 设计中的 action-style Role。

## 8. Admin User 绑定规则

### 8.1 日常授权

- 普通 Admin User 通过现有 Admin Role Assignment 页面选择多个 Role；
- 调整职责只修改该 Admin User 的 `az_user_role`；
- 不修改 Role 定义，不修改代码，不执行 SQL；
- Role 列表不得把某个角色标记为某个用户的“主角色”；
- 普通 Admin User 的业务 Role 绑定不得被重复部署重新计算、补齐或删除。

### 8.2 Default Admin 与首次部署引导

- 每个 Admin User 的 `admin` 绑定仍为 mandatory；
- `admin` Baseline Role 以外不存在按用户名反复恢复的 Role；
- 已有数据库中的 Default Admin 按其当前旧 Role bindings 参与第 7 节通用迁移，不享受用户名特判；
- 空库首次执行 `21_admin_capability_roles.sql` 时，把全部 28 个 built-in Admin Management Role 授予 Default Admin，使新环境可以直接管理全部后台模块；`customer` Customer Baseline 和迁移专用 Custom Role 不在该集合中；
- 该全量初始绑定是 Default Admin 的首次部署策略，不扩大 mandatory `admin` Baseline，也不改变其他 Admin User 的绑定规则；
- `21_admin_capability_roles.sql` 通过目标角色历史绑定区分首次空库授权和重复初始化；后续移除 Default Admin 的任一 Management Role 是普通授权变更，重复初始化不得重新授予；
- 权限全部误删后的恢复属于显式、人工、可审计的 break-glass 运维流程，不通过日常初始化隐式恢复。

### 8.3 现有业务账号仅作为迁移验收数据

- `qi176531`、`qi1767643`、`qi298743` 的用户名不得出现在 Role 定义、候选投影或迁移分支中；
- 已有数据库根据每个 RBAC Subject 的完整迁移前 Effective Access 投影新 Management Roles；
- 空库初始化若继续创建这些账号，只自动绑定 mandatory `admin`，由 Default Admin 后续分配业务能力；
- 重复初始化不得清除、恢复或替换它们的普通 Role 绑定。

## 9. 空库初始化设计

### 9.1 单一角色目录

最后执行的 `apps/server/deploy/sql/21_admin_capability_roles.sql` 作为 30 个 built-in Role（2 个 Baseline Role、28 个 Admin Management Role）及其 grants 的最终权威同步来源。

- `02_admin.sql` 和 `08_customer.sql` 继续在初始化早期创建 `admin`、`customer` Baseline Role，其他 owning scripts 可在其现有顺序中建立所需 Permission；`21_admin_capability_roles.sql` 在末尾按第 6 节精确同步两个 Baseline 的最终 grants，使最终目录只有一个权威结果；
- 其他部署 SQL 继续维护各自拥有的 Permission、Menu 和业务数据；
- `06`、`07`、`10`、`12`、`17`、`18`、`19`、`20` 不再创建粗粒度管理 Role，也不再绑定这些 Role；
- `20_admin_operations.sql` 可以继续创建现有 Admin User，但不得再维护其业务 Role 列表；
- `21_admin_capability_roles.sql` 在全部 Permission 和 Menu 已存在后创建并精确同步第 6 节角色矩阵；仅在全新空库状态下给 Default Admin 一次性绑定全部 28 个 built-in Admin Management Role；不得创建只服务于一次性迁移的 `setting:referral-level:manage`。

### 9.2 重复执行规则

重复执行当前 schema 初始化时：

- 若存在第 6 节目录外的 active built-in Role，在第一个持久写入前拒绝，不自动删除其 assignments；
- 恢复缺失或逻辑删除的 30 个 built-in Role；
- 把全部 30 个 built-in Role（包括 `admin`、`customer` Baseline）的 Permission/Menu grants 精确同步到第 6 节矩阵，删除多余 grants 并恢复缺失 grants；
- 保持 Custom Role 元数据及 grants 不变；
- 保持普通 Admin User 的非 baseline Role 绑定不变；
- 只恢复 mandatory `admin` Baseline Role，不恢复任何非 baseline Role；
- 不重新创建已退役的粗粒度 Role、上一版 action-style Role 或迁移专用 Custom Role。

### 9.3 首次空库授权

`21_admin_capability_roles.sql` 在同步角色目录时识别首次空库状态：

- Default Admin 及其 mandatory `admin` binding 必须存在；
- 所有 Admin User 均不得已有非 baseline active Role binding；
- Default Admin 不得存在第 6 节 28 个 Management Role 的历史 binding；
- 条件满足时给 Default Admin 增加全部 28 个 built-in Admin Management Role；
- 不授予 `customer` Customer Baseline，不创建或授予迁移专用 `setting:referral-level:manage` Custom Role；
- `finance:deposit:view` 与自包含的 `finance:deposit:process` 均按完整 built-in 目录授予；首次空库授权以角色目录完整性为目标，不按迁移前 Effective Access 去除冗余 Role；
- 条件不满足时跳过首次授权并继续精确同步角色目录，不修改任何普通 Role assignment。

## 10. 一次性增量迁移

### 10.1 基线

迁移以前述当前线上版本生产等价数据库快照为唯一数据库前置条件。Git commit 只描述代码来源，不代表线上数据库经历过的 changeset 历史，禁止通过某个 commit 的当前初始化脚本重建空库来替代线上基线。迁移为一次性、非幂等脚本。

2026-09-04 捕获并在恢复后重新验证的权威数据库指纹为：MySQL `8.0.37`；18 个 active Role，其中 17 个 built-in；11 个待退役 Role code；普通运营 Custom Role 为 0；第 6 节 7 个保留 code 按精确指纹存在，23 个新建目标 code 和上一版 action-style code 均不存在；`payment-channel:viewer.built_in=0`；另有升级历史保留的 6 条 inactive Permission target 关系和 2 条 inactive Menu target 关系。inactive-target 关系因目标 `del=1` 不参与 Effective Access，必须报告但不得误判为物理孤儿关系。

发布演练必须通过只读、单事务快照直接克隆该线上版本数据库，再在隔离数据库中执行迁移；当前初始化 SQL 重建的空库不能作为线上数据演练替代品。

### 10.2 持久变更前预检

迁移必须在第一个持久写入前完成并输出：

- 当前数据库名和版本；
- 第 7 节全部旧 Role 的存在、`built_in` 状态和精确 Permission/Menu 指纹；
- 目标 Role code 冲突；
- active Role、Permission、Menu code/name 重复；
- 物理缺失 Role、Permission、Menu 或 Subject 的 active 孤儿关系；
- 指向逻辑删除 Permission/Menu 的 active 历史关系仅作为 inactive-target 报告，不参与 Effective Access，也不阻断迁移；
- 所有受影响 RBAC Subject 的旧 Effective Permission/Menu 集合；
- Custom Role 数量、名称、code、grant 数量和 active assignment 数量；
- Custom Role 名称中是否包含“员”，仅作为命名报告，不改变或阻断 Custom Role。

以下情况必须在持久写入前终止：

- 旧内置 Role grants 已偏离声明基线；
- 目标 code 已被不兼容 Role 占用；
- 存在无法解释的重复或物理孤儿 active relation；
- 任一旧 Role 持有者无法由第 7 节候选投影表达；
- 任一必要 Permission/Menu 缺失或被逻辑删除。

权威基线中的 `payment-channel:viewer` 明确为非 built-in legacy Role；迁移按已知 Role code 和精确 grant 指纹识别并退役它，不得把它误判为普通 Custom Role。

### 10.3 迁移算法

在同一 MySQL Session 和事务内：

1. 把所有受影响 RBAC Subject 的 Effective Permission/Menu 集合保存到临时表；
2. 创建或恢复第 6 节全部 30 个 built-in Role；
3. 精确写入每个 built-in Role 的 Permission/Menu grants，包括两个 Baseline Role；
4. 根据每个 Subject 的完整迁移前 Effective Permission/Menu，在候选模块范围内投影应分配的新 Role；legacy Role code 用于确定候选能力，最终选择不得逐 Role 机械替换，也不得查询或匹配 username；
5. 创建第 1.3 节的共享 Custom Role，并保留所有既有 Custom Role 及其全部关系；
6. 解除所有 legacy Role active bindings；
7. 仅在 legacy Role 已无 active binding 后，逻辑删除其 grants 和 Role；
8. 重新计算每个受影响 Subject 的 Effective Permission/Menu；
9. 除第 10.4 节 allowlist 外，任一增加或减少都必须回滚；
10. 校验通过后提交事务。

禁止通过 `CASE username` 或固定用户列表生成目标角色。迁移前 Effective Access 只用于选择已确认的 built-in Module Role 或第 1.3 节共享 Custom Role，不得据此创建按 Subject 命名的权限快照 Role。

对每个受影响 Subject `s`，迁移必须以以下集合约束预计算目标 assignments：

```text
P0(s) = 迁移前全部 active Role 的 Effective Permission
M0(s) = 迁移前全部 active Role 的 Effective Menu

TargetRole.Permission ⊆ P0(s) ∪ {POST:/payment-bank/list}
TargetRole.Menu       ⊆ M0(s)

P0(s) ⊆ P1(s)
P1(s) - P0(s) ⊆ {POST:/payment-bank/list}
M1(s) = M0(s)
```

`POST:/payment-bank/list` 只有在第 10.4 节条件成立时才能进入差异集合，不能作为任意候选 Role 的通用扩权额度。

### 10.4 允许的权限差异

本轮不新增接口或 Menu 资源，因此：

- Effective Menu 必须完全相等；
- Effective Permission 默认必须完全相等；
- 旧 `customer:manager` 或 `withdrawal:manager` 持有者可因自包含的客户提现账户管理或客户提现执行新增 `POST:/payment-bank/list`；
- `POST:/payment-bank/list` 是唯一允许新增的 Effective Permission，且不得同时新增 `PaymentBank` 页面 Menu 或任何 Payment Bank 写 Permission；
- `POST:/payment-channel/list` 不在增量 allowlist 中；当前 `deposit:operator` 持有者原本通过 `payment-channel:viewer` 获得它，若实际基线缺失则预检失败；
- 不允许删除任何旧 Effective Permission；
- 若该 Subject 原本通过其他 Role 已拥有该 Permission，则其实际 Effective Permission 仍应完全相等。

### 10.5 Custom Role

- 不修改任何既有 Custom Role 的 code、name、remark、grants 或 assignments；
- 第 1.3 节的 `setting:referral-level:manage` 是本轮唯一允许创建的 Custom Role；
- 不尝试把 Custom Role 自动拆成 Management Roles；
- 不自动生成 Custom snapshot Role；
- 若 Custom Role 直接引用将退役但并未删除的 Permission/Menu，不需要转换；本轮退役的是 Role，不是 Permission/Menu；
- 若 Custom Role 使用目标 Role code，迁移在预检阶段终止。

“名称不含员”是本次内置角色目录的强制规则。由于本轮明确不修改 Admin 校验逻辑，既有和未来 Custom Role 只接受命名提示，不通过 migration 擅自改名或阻断发布。

## 11. 测试与验收

### 11.1 角色目录与精确矩阵

Schema 测试必须逐 Role 精确断言：

- 30 个 built-in Role，分组为 Baseline 2、Customer 4、Finance 9、Setting 4、Content 4、Market 2、保留有界角色 5；
- built-in grants 合计 207 条 Role-Permission 和 153 条 Role-Menu；
- Role code、name、remark、`built_in=1` 与第 6 节完全相等；
- 每个 Role 的完整 Permission code 和 Menu name 集合与第 6 节完全相等；
- 每个页面 Menu 具有完整祖先闭包，每个职责按钮只出现在声明的 Role；
- 自包含的跨模块只读依赖没有带入被依赖模块的 Page Menu 或写 Permission；
- 新 Role code 只使用 `view`、`manage`、`process`、`review`、`execute` 动作词；五个保留 code 是 `manager/viewer` 兼容例外；
- 全部 built-in Role name 不包含“员”；
- 第 7.3 节 Custom Role 为 `built_in=0`、2P/3M，只允许由一次性迁移创建，不进入可重复 built-in seed；
- 11 个 Legacy Role、四个上一版岗位 Role、`migration:access-snapshot:*` 和上一版 92 Role 设计中的 action-style Role 均不 active。

除第 6 节声明的自包含查询、共享诊断和跨模块只读依赖外，不得出现未声明的重复签名或 Role 包含关系。

### 11.2 Admin User 与 Role 独立性

测试必须证明：

1. 一个测试 Admin User 可同时绑定 `customer:account:manage` 和 `customer:withdrawal-account:manage`；
2. 第二个测试 Admin User 可绑定同一个 `customer:account:manage`；
3. 从第一个 Admin User 移除 `customer:account:manage` 后：
   - 第一个 Admin User 仍可通过自包含的 `customer:withdrawal-account:manage` 进入客户列表、查询客户和管理客户提现账户；
   - 第一个 Admin User 不再拥有密码、支付密码、客户状态或真实客户分类修改能力；
   - 第二个 Admin User 的 Effective Access 不变；
   - 两个 Role 的 grants 均不变；
4. 每个 Management Role 与 mandatory `admin` 单独组合时均可完成其命名职责，不要求另配查看 Role 或被依赖模块的管理 Role；
5. `admin` Baseline Role 仍不可解除；
6. 调整普通角色只改变目标 Admin User 的 `az_user_role`。

### 11.3 客户提现账户场景

测试 Admin User 仅拥有 `admin` 与 `customer:withdrawal-account:manage` 时：

- 可以看到 `Customer` 和 `CustomerList`；
- 可以查询客户列表、详情和团队；
- 可以打开客户提现账户操作并查询当前账户；
- 可以查询 Payment Bank 和 Provider Bank Code 列表；
- 可以通过当前 upsert 接口创建或替换提现账户；
- 看不到 `PaymentBank` 管理页面；
- 无权调用 Payment Bank page/create/update/import；
- 无权执行客户密码、状态、余额、推荐等级、分类或收益率修改。

### 11.4 模块聚合与职责拆分

至少验证：

- `content:banner:manage` 拥有 Banner 的查询、创建、修改、启用、禁用和删除，但不获得 News、Announcement 或 About Us 权限；
- `finance:payment-bank:manage` 拥有查询、创建、修改和导入，enabled 随 update 管理，但不获得 Payment Channel 管理；
- `market:product:manage` 可查询、创建、修改（含 status）和删除 Product，并只读 Category 选项，但不能进入或修改 Product Category；
- `finance:deposit:view` 只有列表、详情和页面所需 Payment Channel 列表；
- `finance:deposit:process` 自包含查看、Provider Order Query、人工完成和三项支付诊断，但不包含支付交易列表；
- `finance:withdrawal:review` 自包含查看、批准、驳回和备注，不包含打款、人工结果确认、收款信息修改、终止或诊断；
- `finance:withdrawal:execute` 自包含查看、收款信息修改、打款、人工结果确认、终止和三项支付诊断，但不包含批准、驳回、备注或支付交易列表；
- `finance:payment-transaction-diagnostics:view` 可独立查看支付交易列表和完整诊断；
- Payment Bank、Payment Channel 和 Product 的状态修改均保留在现有 update Permission 内，不创建独立启停 Role。

### 11.5 迁移投影与重复初始化

迁移集成测试必须从第 10.1 节生产等价基线夹具开始，并断言：

- 初始为 18 个 active Role、17 个 built-in、11 个 Legacy Role、0 个目标 action-style Role 和 0 个 migration procedure；
- 迁移只按匿名 RBAC Subject 的完整 Effective Permission/Menu 投影，修改 username、昵称或 Subject ID 不改变结果；
- 迁移前存在四种 Legacy Role assignment 签名，迁移后 Permission 计数分别为 `93 -> 94`、`146 -> 146`、`111 -> 111`、`48 -> 49`，Menu 计数分别保持 `76`、`118`、`92`、`29`；
- Issue #59 的后续幂等迁移为四个 Customer Management Role 增加 `GET:/customer/team-info/{id}`；持有任一这些角色的 Subject 仅新增该 Team Info 读取能力，不新增 Menu、按钮或其他 Customer 操作；
- 两个 Subject 绑定 `setting:referral-level:manage`，拥有完整推荐规则的 Subject 只绑定 built-in `setting:referral-rules:manage`；
- 两个 Subject 的唯一新增 Effective Permission 为 `POST:/payment-bank/list`，其他 Subject Permission 完全相等，所有 Subject Menu 完全相等；
- `deposit:operator + payment-channel:viewer` 成功投影到 `finance:deposit:process` 并退役 viewer；
- 单独持有 `deposit:operator` 且缺少 `POST:/payment-channel/list`、单独持有 `payment-channel:viewer`，或无法无扩权表达 `setting:manager/support:manager` 的意外组合，均在第一个持久写入前终止；
- 未持有 Legacy Role 的 Subject、所有普通 Custom Role 的元数据、grants 和 assignments 完全不变；
- 成功后为 30 个 built-in Role 和 1 个第 7.3 节 Custom Role，共 31 个 active Role；
- 11 个 Legacy Role 的 active bindings、grants 和 Role 均已逻辑退役；
- 任一校验失败均回滚整个事务，migration procedure 最终不存在；
- migration 第二次执行在持久写入前拒绝；
- 重复执行完整 current-schema 初始化后，30 个 built-in grants 被精确维护，第 7.3 节 Custom Role和普通 Admin User assignments 不被重写；
- 重复初始化只恢复 mandatory `admin`，不会恢复 Default Admin 已解除的任何 Management Role；
- 首次空库执行 `21_admin_capability_roles.sql` 时只给 Default Admin 授予全部 28 个 built-in Admin Management Role，三个预置 `qi*` Admin User 仍只有 mandatory `admin`；后续执行不会恢复已解除的 Management Role。

### 11.6 代码范围守卫

实现 PR 必须断言以下生产代码没有变化：

```text
apps/admin/src/**
apps/server/gnilc-auth/**/src/main/**
apps/server/fission-core/src/main/java/**
```

若实现过程中发现必须修改上述生产代码才能满足某项更细权限，应停止并另开 Issue，不得扩大本 Issue 范围。

## 12. 部署与缓存

一次性 migration 的发布顺序：

1. 停止应用写入；
2. 完成并验证数据库备份；
3. 确认数据库指纹符合声明基线；
4. 执行一次 migration；
5. 验证角色矩阵、用户 Effective Access 和 Custom Role 保留结果；
6. 精确删除 Redis：
   - `sys:admin:role-codes:*`
   - `sys:admin:menu-access-codes:*`
   - `sys:admin:menu-routes:*`
7. 重启全部 Server 节点，清除 JVM Permission caches；
8. 健康检查后恢复流量；
9. 要求已登录 Admin 完整刷新页面或重新登录以重新加载角色和菜单。

不得使用 `FLUSHDB` 或删除整个 `sys:admin:*`，否则会误删 Admin Session keys。

## 13. 完成定义

只有同时满足以下条件，本 Issue 才可视为实施完成：

- 角色目录不包含岗位角色或用户快照角色；
- 角色目录精确包含 30 个 built-in Role、207 条 Role-Permission 和 153 条 Role-Menu，迁移后另有唯一的 `setting:referral-level:manage` Custom Role；
- Admin User 与 Role 保持多对多且可独立调整；
- 第 6 节全部角色矩阵被 SQL 和测试精确实现；
- 旧粗粒度 Role 已在全部绑定迁移后退役；
- 普通用户角色绑定不再被部署 SQL 覆盖；
- 客户提现账户场景可仅通过角色分配完成；
- 只有本 Spec 明确确认的长期职责边界才通过多个内置 Role 分配，其他变体通过 Custom Role 表达；
- 共用修改接口没有被人为拆分；
- Custom Role 和普通 assignments 可跨重复初始化保留；
- 不存在上一版 92 Role 设计中的 action-style Role；
- Admin、gnilc-auth 和业务生产代码保持本轮实施起点原样；
- 增量 SQL 已在生产等价基线副本上完整演练并通过回滚/校验流程。
