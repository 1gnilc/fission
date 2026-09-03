# Admin 能力型角色重组 Spec

## 1. 文档状态

- 状态：已确认，实施完成（尚未推送或创建 PR）
- Issue：[GitHub Issue #54](https://github.com/1gnilc/fission/issues/54)
- 代码与数据库基线：`main@ec6156dd58bc95a1221231270b4c68e3c4c4646a`
- 目标：重组 Admin 内置角色目录，使后台用户通过多个可组合、可独立撤销的能力型角色获得权限
- 本文整体取代上一版围绕 `system:administrator`、`business:administrator`、`operations:administrator`、`business:operator` 的设计

用户已于 2026-09-03 明确确认进入实施阶段。本次授权仅覆盖本文范围，不包含推送、创建 PR 或执行生产数据库迁移。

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

### 3.3 Capability Role

Capability Role（能力型角色）是一个可独立授予、可独立撤销的有界管理能力，例如：

- `customer:view`：客户查看；
- `customer:status:update`：客户状态修改；
- `customer:withdrawal-account:manage`：客户提现账户管理；
- `content:banner:update`：Banner 修改；
- `content:banner:disable`：Banner 禁用；
- `content:banner:remove`：Banner 删除。

能力型角色描述“允许做什么”，不描述“谁来做”或“这个人是什么岗位”。

“能力型角色”是本文对现有领域术语 Management Role 的设计限定，不是新的授权实体。实施时同步更新 `apps/admin/CONTEXT.md` 中已经指向 `content:manager` 等旧粗角色的示例，但不修改 Admin 运行时代码。

### 3.4 Custom Role

现有 Custom Role 继续由运营人员通过原有 Role 管理页面创建和维护。Custom Role 可以承载某一环境中特有、但仍具有明确业务含义的权限组合。

不得自动创建按用户名、昵称或历史权限签名命名的 Custom Role。

### 3.5 关系与有效权限

继续使用现有关系：

```text
Admin User -> RBAC Subject -> 1..N Role -> Permission + Menu
```

- 每个 Admin User 至少拥有 mandatory `admin`，并可拥有 0..N 个 Capability Role 或 Custom Role；
- 一个 Role 可以分配给多个 Admin User；
- 有效 Permission 和 Menu 继续采用现有并集语义；
- 从一个 Admin User 解除一个 Role，不修改 Role 本身，也不影响该 Role 的其他持有者；
- 不新增 User-Permission 直接关系、Deny、Role 继承、Grant Bundle 或新授权表。

## 4. 本轮范围

### 4.1 包含

- 重新规划 Admin 内置 Capability Role 目录；
- 精确维护每个内置 Capability Role 的 Permission 和 Menu 集合；
- 按旧 Role code 将所有现有持有者迁移到多个 Capability Role；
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

### 5.2 当前系统支持的最大颗粒度

角色颗粒度不能超过当前 HTTP Permission Target 和现有 Admin 可见性边界：

- 只有独立接口且当前 UI 可独立控制的操作，才能独立成角色；
- 同一修改接口同时修改普通字段和状态时，整个接口属于“修改”角色；
- 同一 access code 当前控制多个操作时，本次将这些操作放在同一个角色中；
- 没有独立 access code 的当前可见操作必须并入其页面或现有操作角色，避免按钮可见但请求必然返回 403；
- 不为了得到更细角色而修改或拆分业务接口。

因此本轮明确采用以下现状边界：

| 当前边界 | 本轮角色处理 |
| --- | --- |
| Customer Detail 和 Team 操作没有独立 Button access code | `customer:view` 同时包含列表、详情和团队查询 |
| Payment Channel 的 Mch Balance Query 没有独立 Button access code | `finance:payment-channel:view` 同时包含列表、详情和余额查询 |
| I18n Create 和 Update 共用 `system:i18n-message:save` | 一个“国际化消息维护”角色同时包含 create/save |
| Deposit Completion Drawer 中的 Provider Order Query 没有独立 access code | `finance:deposit:complete` 同时包含完成和订单查询 |
| Withdrawal Initiate 和 Retry 共用 `finance:withdrawal:transfer` | 一个“提现转账”角色同时包含发起、重试、通道查询和订单查询 |
| Payment Bank update 同时修改名称、Provider Bank Codes 和 enabled | 全部归 `finance:payment-bank:update` |
| Payment Channel update 同时修改配置、Secret、priority 和 enabled | 全部归 `finance:payment-channel:update` |
| Product update 同时修改资料、经济参数和 status | 全部归 `market:product:update` |
| Customer status update 同时支持启用和禁用 | 全部归 `customer:status:update` |
| Withdrawal Account save 同时支持首次创建和替换 | 全部归 `customer:withdrawal-account:manage` |

### 5.3 View Role 与 Action Role

- 第 6.2 至 6.8 节中被拆分的每个可导航业务资源拥有一个 `*:view` Role；第 6.1 节保留角色是显式例外。
- 被本目录列为可独立授予的业务操作拥有一个 Action Role；本规则不把第 6.1 节保留的有界技术管理角色机械拆散。
- Action Role 的最终 grants 必须物化其所在资源 View Role 的全部 grants，再增加操作 Permission 和 Button Menu。
- 这里的“包含 View Role”只是本 Spec 的矩阵简写；数据库中仍是两个互不继承的普通 Role，Action Role 必须直接拥有完整关系行。
- 旧 Role 迁移时同时分配 View Role 和相应 Action Roles。以后移除 Action Role 后，View Role 仍可保留只读访问。

### 5.4 菜单闭包

- 每个 Page Menu 必须同时授予其全部 Catalog 祖先；
- Action Role 必须包含页面祖先、Page Menu 和对应 Button Menu；
- 不得因为选择 Page Menu 自动授予其他 Button Menu；
- 本轮只使用 `main@ec6156dd` 已存在的 Menu，不新增 Menu 或 access code。

## 6. 权威角色目录

下表中的 Permission code 和 Menu name 均是精确值。

“基于某 View Role”表示最终 SQL 必须复制该 View Role 的全部 Permission/Menu grants，再增加表中列出的 grants。运行时不存在 Role 继承。

### 6.1 保留的 Baseline 与有界管理角色

| Role code | 目标名称 | 目标 remark | Permission/Menu | 处理 |
| --- | --- | --- | --- | --- |
| `admin` | Admin 基础访问 | Admin User 基础访问 | 保持 `main@ec6156dd` 的 9 条基线 Permission 与 `Dashboard`, `Profile` 不变 | 保留 code 和 grants；每个 Admin User 必须拥有 |
| `customer` | 客户基础访问 | Customer 基础访问 | 保持 `main@ec6156dd` 的 30 条 Customer Permission 不变，无 Menu | 保留 code 和 grants |
| `rbac:manager` | RBAC 管理 | 维护后台用户、角色、权限和菜单 | 保持 `main@ec6156dd` 的 27 条 Permission 与 20 条 Menu 不变 | 保留；它是一个高权限但有界的访问管理能力，不是岗位角色 |
| `i18n:manager` | 国际化配置管理 | 维护动态国际化配置 | 保持 `main@ec6156dd` 的 6 条 Permission 与 4 条 Menu 不变 | 保留；当前 Create/Update UI 共用同一 access code |
| `image:manager` | 托管图片管理 | 查看和删除托管图片 | 保持 `main@ec6156dd` 的 2 条 Permission 与 3 条 Menu 不变 | 保留；上传 Permission 仍来自 Baseline Role |
| `statistics:viewer` | 运营统计查看 | 查看运营统计数据 | `POST:/statistics/overview`; `POST:/statistics/range`；无额外 Menu | 保留 code，因当前 Dashboard 按该 code 选择组件 |
| `customer-ledger:viewer` | 客户账本查看 | 查看客户余额账本 | `POST:/customer-ledger-admin/page`; `Finance`, `Ledger` | 保留 code 和 grants |

`admin` 的 9 条基线 Permission 为：

```text
GET:/sys/admin/menu/access-codes
GET:/sys/admin/menu/routes
GET:/sys/admin/role-codes
GET:/sys/admin/user-info
POST:/image/finalize
POST:/image/presign
POST:/sys/admin/password/update
POST:/sys/admin/user-info/update
POST:/sys/i18n-message/bundle/{category}
```

保留 `rbac:manager` 的原因是当前 Admin create/update DTO 本身可以携带 `roleCodes`，角色分配并不是可从后台用户创建/修改中完全拆开的独立接口能力；在“不修改原接口”的范围内将其机械拆成多个内置 Role 会产生虚假的安全边界。需要更窄的 IAM 职责时，运营人员仍可通过当前 Custom Role 页面选择精确 Permission/Menu。

所有新 Capability Role 的 `remark` 采用确定性规则：`<角色名称>能力`。第 6.1 节保留角色使用表中明确给出的 remark。

本目录合计 92 个内置 Role（含 `admin`、`customer` 和第 6.1 节保留角色）。数量来自当前实际资源与可独立操作，不通过岗位大角色压缩。现有 Role Assignment Drawer 仍以平铺、可筛选列表展示；本轮不增加分组或矩阵 UI，这是“不修改 Admin 代码”的明确交互限制。Role code 按 `domain:resource:action` 排列，日常用户只分配其实际职责所需的少量 Role。

### 6.2 Setting Roles

每个 Update Role 物化同一行 View Role 的全部 grants。

| View Role / 名称 | View Permission | Page Menu | Update Role / 名称 | Update Permission | Button Menu |
| --- | --- | --- | --- | --- | --- |
| `setting:reg:view` / 注册设置查看 | `POST:/setting/reg` | `System`, `RegSetting` | `setting:reg:update` / 注册设置修改 | `POST:/setting/reg/update` | `RegSettingUpdate` |
| `setting:payment:view` / 支付设置查看 | `POST:/setting/payment` | `System`, `PaymentSetting` | `setting:payment:update` / 支付设置修改 | `POST:/setting/payment/update` | `PaymentSettingUpdate` |
| `setting:withdrawal:view` / 提现设置查看 | `POST:/setting/withdrawal` | `System`, `WithdrawalSetting` | `setting:withdrawal:update` / 提现设置修改 | `POST:/setting/withdrawal/update` | `WithdrawalSettingUpdate` |
| `setting:work:view` / 工作计划查看 | `POST:/setting/work` | `System`, `WorkSetting` | `setting:work:update` / 工作计划修改 | `POST:/setting/work/update` | `WorkSettingUpdate` |
| `setting:referral-level:view` / 推荐层级设置查看 | `POST:/setting/referral-level` | `System`, `ReferralLevelSetting` | `setting:referral-level:update` / 推荐层级设置修改 | `POST:/setting/referral-level/update` | `ReferralLevelSettingUpdate` |
| `setting:referral-tier:view` / 推荐等级设置查看 | `POST:/referral-tier/rules` | `Finance`, `ReferralTier` | `setting:referral-tier:update` / 推荐等级设置修改 | `POST:/referral-tier/update` | `ReferralTierUpdate` |
| `setting:customer-support:view` / 客户支持设置查看 | `POST:/setting/customer-support/query` | `System`, `CustomerSupportSetting` | `setting:customer-support:update` / 客户支持设置修改 | `POST:/setting/customer-support/update` | `CustomerSupportSettingUpdate` |
| `setting:log:view` / 设置日志查看 | `POST:/setting/log/page` | `System`, `SettingLog` | 无 | 无 | 无 |

### 6.3 Customer Roles

#### Customer View Role

| Role code | 名称 | Permission | Menu |
| --- | --- | --- | --- |
| `customer:view` | 客户查看 | `POST:/customer/page`; `GET:/customer/info/{id}`; `POST:/customer/team/page` | `Customer`, `CustomerList` |

当前 Detail 和 Team 按钮没有独立 access code，因此二者属于当前 `customer:view` 边界。

#### Customer Action Roles

下列角色全部基于 `customer:view`。

| Role code | 名称 | 追加 Permission | 追加 Menu |
| --- | --- | --- | --- |
| `customer:password:replace` | 客户登录密码替换 | `POST:/customer/password/replace` | `CustomerReplacePassword` |
| `customer:payment-password:reset` | 客户支付密码重置 | `POST:/customer/payment-password/reset` | `CustomerResetPaymentPassword` |
| `customer:status:update` | 客户状态修改 | `POST:/customer/status/update` | `CustomerUpdateStatus` |
| `customer:real-customer:update` | 真实客户分类修改 | `POST:/customer/real-customer/update` | `CustomerUpdateRealCustomer` |
| `customer:balance:add` | 客户余额增加 | `POST:/customer/balance/add` | `CustomerBalanceAdd` |
| `customer:balance:deduct` | 客户余额扣减 | `POST:/customer/balance/deduct` | `CustomerBalanceDeduct` |
| `customer:referral-tier:update` | 客户推荐等级修改 | `POST:/customer-referral-tier/update/{customerId}` | `CustomerReferralTierUpdate` |
| `customer:referral-tier:automatic` | 客户推荐等级自动升级启用 | `POST:/customer-referral-tier/automatic/{customerId}` | `CustomerReferralTierAutomatic` |
| `customer:daily-earning-rate:update` | 客户收益率修改 | `POST:/customer/daily-earning-rate/update` | `CustomerDailyEarningRate` |
| `customer:withdrawal-account:manage` | 客户提现账户管理 | `POST:/customer/withdrawal-account/{customerId}`; `POST:/customer/withdrawal-account/save`; `POST:/payment-bank/list` | `CustomerWithdrawalAccount` |

`customer:withdrawal-account:manage` 明确不包含：

```text
PaymentBank 页面
POST:/payment-bank/page
POST:/payment-bank/create
POST:/payment-bank/update/{id}
POST:/payment-bank/import
其他 Customer 修改接口或 Button Menu
```

它使用现有 `POST:/payment-bank/list` 取得 Payment Bank 和 Provider Bank Code 数据，不新增选项接口。

该现有列表返回 `id/name/symbol/providerBankCodes/enabled`，因此提现账户角色会获得这些只读数据；这是“不新增窄查询接口”的明确数据暴露边界，但它仍不授予 Payment Bank 页面或任何写接口。

### 6.4 Finance View Roles

| Role code | 名称 | Permission | Menu |
| --- | --- | --- | --- |
| `finance:payment-channel:view` | 支付通道查看及余额查询 | `POST:/payment-channel/list`; `POST:/payment-channel/info/{id}`; `POST:/payment-channel/query-mch-balance/{id}` | `Finance`, `PaymentChannel` |
| `finance:payment-bank:view` | 支付银行查看 | `POST:/payment-bank/list`; `POST:/payment-bank/page` | `Finance`, `PaymentBank` |
| `finance:deposit-amount:view` | 充值金额查看 | `POST:/deposit-amount-option/list` | `Finance`, `DepositAmount` |
| `finance:withdrawal-amount:view` | 提现金额查看 | `POST:/withdrawal-amount-option/list` | `Finance`, `WithdrawalAmount` |
| `finance:deposit:view` | 客户充值查看 | `POST:/payment-channel/list`; `POST:/deposit-admin/page`; `POST:/deposit-admin/info/{transactionNo}` | `Customer`, `Deposit` |
| `finance:withdrawal:view` | 客户提现查看 | `POST:/withdrawal-admin/pending-count`; `POST:/withdrawal-admin/page`; `POST:/withdrawal-admin/info/{id}` | `Customer`, `Withdrawal` |
| `finance:payment-transaction:view` | 支付交易诊断查看 | `POST:/payment-transaction/page`; `POST:/payment-transaction/data/{id}`; `POST:/provider-callback-log/page`; `POST:/provider-callback-log/payload/{id}` | `Finance`, `PaymentTransaction`, `Customer`, `PaymentTransactionData`, `ProviderCallbackLog`, `ProviderCallbackPayload` |

`finance:deposit:view` 包含当前页面加载所必需的 `POST:/payment-channel/list`，修复旧 `deposit:operator` 需要额外补 `payment-channel:viewer` 才能完整加载页面的问题。

该现有列表会返回 Payment Channel 的 `title/provider/providerChannelCode/mchId/appId`、各类 Endpoint、priority、enabled 和 available balance。它不返回 Secret，但仍属于完整配置读取；在本轮不新增窄接口的范围内，这是 Deposit 页面完整可用必须接受的授权边界。

### 6.5 Finance Action Roles

| Role code | 名称 | 基于 | 追加 Permission | 追加 Menu |
| --- | --- | --- | --- | --- |
| `finance:payment-channel:create` | 支付通道创建 | `finance:payment-channel:view` | `POST:/payment-channel/create` | `PaymentChannelCreate` |
| `finance:payment-channel:update` | 支付通道修改 | `finance:payment-channel:view` | `POST:/payment-channel/update/{id}` | `PaymentChannelUpdate` |
| `finance:payment-bank:create` | 支付银行创建 | `finance:payment-bank:view` | `POST:/payment-bank/create` | `PaymentBankCreate` |
| `finance:payment-bank:update` | 支付银行修改 | `finance:payment-bank:view` | `POST:/payment-bank/update/{id}` | `PaymentBankUpdate` |
| `finance:payment-bank:import` | 支付银行导入 | `finance:payment-bank:view` | `POST:/payment-bank/import` | `PaymentBankImport` |
| `finance:deposit-amount:create` | 充值金额创建 | `finance:deposit-amount:view` | `POST:/deposit-amount-option/create` | `DepositAmountCreate` |
| `finance:deposit-amount:update` | 充值金额修改 | `finance:deposit-amount:view` | `POST:/deposit-amount-option/update/{optionId}` | `DepositAmountUpdate` |
| `finance:deposit-amount:remove` | 充值金额删除 | `finance:deposit-amount:view` | `POST:/deposit-amount-option/remove/{optionId}` | `DepositAmountRemove` |
| `finance:withdrawal-amount:create` | 提现金额创建 | `finance:withdrawal-amount:view` | `POST:/withdrawal-amount-option/create` | `WithdrawalAmountCreate` |
| `finance:withdrawal-amount:update` | 提现金额修改 | `finance:withdrawal-amount:view` | `POST:/withdrawal-amount-option/update/{optionId}` | `WithdrawalAmountUpdate` |
| `finance:withdrawal-amount:remove` | 提现金额删除 | `finance:withdrawal-amount:view` | `POST:/withdrawal-amount-option/remove/{optionId}` | `WithdrawalAmountRemove` |
| `finance:deposit:complete` | 客户充值完成 | `finance:deposit:view` | `POST:/deposit-admin/complete/{transactionNo}`; `POST:/deposit-admin/query-order/{transactionNo}` | `DepositComplete` |
| `finance:withdrawal:approve` | 客户提现批准 | `finance:withdrawal:view` | `POST:/withdrawal-admin/approve/{id}` | `WithdrawalApprove` |
| `finance:withdrawal:reject` | 客户提现驳回 | `finance:withdrawal:view` | `POST:/withdrawal-admin/reject/{id}` | `WithdrawalReject` |
| `finance:withdrawal:transfer` | 客户提现转账 | `finance:withdrawal:view` | `POST:/withdrawal-admin/transfer-channels/{id}`; `POST:/withdrawal-admin/initiate-transfer/{id}`; `POST:/withdrawal-admin/retry-transfer/{id}`; `POST:/withdrawal-admin/query-transfer-order/{transactionNo}` | `WithdrawalTransfer` |
| `finance:withdrawal:transfer-acknowledged` | 提现转账已受理确认 | `finance:withdrawal:view` | `POST:/withdrawal-admin/query-transfer-order/{transactionNo}`; `POST:/withdrawal-admin/confirm-transfer-acknowledged/{id}` | `WithdrawalTransferAcknowledged` |
| `finance:withdrawal:transfer-succeeded` | 提现转账成功确认 | `finance:withdrawal:view` | `POST:/withdrawal-admin/query-transfer-order/{transactionNo}`; `POST:/withdrawal-admin/confirm-transfer-succeeded/{id}` | `WithdrawalTransferSucceeded` |
| `finance:withdrawal:transfer-failed` | 提现转账失败确认 | `finance:withdrawal:view` | `POST:/withdrawal-admin/query-transfer-order/{transactionNo}`; `POST:/withdrawal-admin/confirm-transfer-failed/{id}` | `WithdrawalTransferFailed` |
| `finance:withdrawal:recipient` | 提现收款信息修改 | `finance:withdrawal:view` | `POST:/payment-bank/list`; `POST:/withdrawal-admin/recipient/{id}` | `WithdrawalRecipient` |
| `finance:withdrawal:terminate` | 提现转账终止 | `finance:withdrawal:view` | `POST:/withdrawal-admin/terminate-transfer/{id}` | `WithdrawalTerminate` |
| `finance:withdrawal:remark` | 提现备注修改 | `finance:withdrawal:view` | `POST:/withdrawal-admin/remark/{id}` | `WithdrawalRemark` |
| `finance:deposit:evidence:view` | 客户充值诊断查看 | `finance:deposit:view` | `POST:/payment-transaction/data/{id}`; `POST:/provider-callback-log/page`; `POST:/provider-callback-log/payload/{id}` | `PaymentTransactionData`, `ProviderCallbackLog`, `ProviderCallbackPayload` |
| `finance:withdrawal:evidence:view` | 客户提现诊断查看 | `finance:withdrawal:view` | `POST:/payment-transaction/data/{id}`; `POST:/provider-callback-log/page`; `POST:/provider-callback-log/payload/{id}` | `PaymentTransactionData`, `ProviderCallbackLog`, `ProviderCallbackPayload` |

三个诊断接口和 access code 当前在充值、提现、支付交易页面之间共享，不能形成真正的数据域隔离。本轮用三个完整页面能力表达其入口：充值诊断、提现诊断、支付交易诊断。持有其中任一诊断角色的用户，如果同时能进入其他相关页面，也会拥有相同诊断接口和按钮；这是当前共享 Target 的已知边界，不在角色名称中伪装成行级隔离。

### 6.6 Content View Roles

| Role code | 名称 | Permission | Menu |
| --- | --- | --- | --- |
| `content:banner:view` | Banner 查看 | `POST:/banner/page` | `Content`, `Banner` |
| `content:news:view` | News 查看 | `POST:/news/page` | `Content`, `News` |
| `content:announcement:view` | Announcement 查看 | `POST:/announcement/page` | `Content`, `Announcement` |
| `content:about-us:view` | About Us 查看 | `POST:/about-us/info` | `Content`, `AboutUs` |

### 6.7 Content Action Roles

| Role code | 名称 | 基于 | 追加 Permission | 追加 Menu |
| --- | --- | --- | --- | --- |
| `content:banner:create` | Banner 创建 | `content:banner:view` | `POST:/banner/create` | `BannerCreate` |
| `content:banner:update` | Banner 修改 | `content:banner:view` | `POST:/banner/update/{id}` | `BannerUpdate` |
| `content:banner:enable` | Banner 启用 | `content:banner:view` | `POST:/banner/enable/{id}` | `BannerEnable` |
| `content:banner:disable` | Banner 禁用 | `content:banner:view` | `POST:/banner/disable/{id}` | `BannerDisable` |
| `content:banner:remove` | Banner 删除 | `content:banner:view` | `POST:/banner/remove/{id}` | `BannerRemove` |
| `content:news:create` | News 创建 | `content:news:view` | `POST:/news/create` | `NewsCreate` |
| `content:news:update` | News 修改 | `content:news:view` | `POST:/news/update/{id}` | `NewsUpdate` |
| `content:news:enable` | News 启用 | `content:news:view` | `POST:/news/enable/{id}` | `NewsEnable` |
| `content:news:disable` | News 禁用 | `content:news:view` | `POST:/news/disable/{id}` | `NewsDisable` |
| `content:news:view-count` | News 浏览量修改 | `content:news:view` | `POST:/news/view-count/{id}` | `NewsViewCount` |
| `content:news:remove` | News 删除 | `content:news:view` | `POST:/news/remove/{id}` | `NewsRemove` |
| `content:announcement:create` | Announcement 创建 | `content:announcement:view` | `POST:/announcement/create`; `POST:/announcement/recipient/search` | `AnnouncementCreate` |
| `content:announcement:update` | Announcement 修改 | `content:announcement:view` | `POST:/announcement/info/{id}`; `POST:/announcement/recipient/search`; `POST:/announcement/update/{id}` | `AnnouncementUpdate` |
| `content:announcement:enable` | Announcement 启用 | `content:announcement:view` | `POST:/announcement/enable/{id}` | `AnnouncementEnable` |
| `content:announcement:disable` | Announcement 禁用 | `content:announcement:view` | `POST:/announcement/disable/{id}` | `AnnouncementDisable` |
| `content:announcement:remove` | Announcement 删除 | `content:announcement:view` | `POST:/announcement/remove/{id}` | `AnnouncementRemove` |
| `content:about-us:update` | About Us 修改 | `content:about-us:view` | `POST:/about-us/update` | `AboutUsUpdate` |

### 6.8 Market Roles

| Role code | 名称 | Permission | Menu |
| --- | --- | --- | --- |
| `market:category:view` | Product Category 查看 | `POST:/market/category/list` | `MarketManagement`, `ProductCategory` |
| `market:product:view` | Product 查看 | `POST:/market/product/page` | `MarketManagement`, `Product` |

| Role code | 名称 | 基于 | 追加 Permission | 追加 Menu |
| --- | --- | --- | --- | --- |
| `market:category:create` | Product Category 创建 | `market:category:view` | `POST:/market/category/create` | `ProductCategoryCreate` |
| `market:category:update` | Product Category 修改 | `market:category:view` | `POST:/market/category/update` | `ProductCategoryUpdate` |
| `market:category:remove` | Product Category 删除 | `market:category:view` | `POST:/market/category/remove/{id}` | `ProductCategoryRemove` |
| `market:product:create` | Product 创建 | `market:product:view` | `POST:/market/category/list`; `POST:/market/product/create` | `ProductCreate` |
| `market:product:update` | Product 修改 | `market:product:view` | `POST:/market/category/list`; `POST:/market/product/update` | `ProductUpdate` |
| `market:product:remove` | Product 删除 | `market:product:view` | `POST:/market/product/remove/{id}` | `ProductRemove` |

`market:product:update` 包含当前 update 接口支持的 Product status 修改，不再单独创建启停角色。

## 7. 旧角色处理矩阵

角色目录先按第 6 节独立定义，下面的迁移映射只负责把旧绑定转换为多个新角色，不参与定义新角色的含义。

| 旧 Role code | 处理 | 目标 Capability Roles |
| --- | --- | --- |
| `admin` | 保留 | `admin` |
| `customer` | 保留 | `customer` |
| `rbac:manager` | 保留并改名 | `rbac:manager` |
| `i18n:manager` | 保留并改名 | `i18n:manager` |
| `image:manager` | 保留并改名 | `image:manager` |
| `statistics:viewer` | 保留并改名 | `statistics:viewer` |
| `customer-ledger:viewer` | 保留并改名 | `customer-ledger:viewer` |
| `payment-channel:viewer` | 退役 | 不直接映射；对每个 active holder 计算迁移后的投影 Effective Permission，只有投影中仍包含 `POST:/payment-channel/list` 才可退役，否则预检终止 |
| `setting:manager` | 拆分后退役 | `setting:reg:view`, `setting:reg:update`, `setting:payment:view`, `setting:payment:update`, `setting:withdrawal:view`, `setting:withdrawal:update`, `setting:referral-level:view`, `setting:referral-level:update`, `setting:referral-tier:view`, `setting:referral-tier:update`, `setting:log:view` |
| `business-setting:manager` | 拆分后退役 | `setting:reg:view`, `setting:reg:update`, `setting:payment:view`, `setting:payment:update`, `setting:withdrawal:view`, `setting:withdrawal:update`, `setting:work:view`, `setting:work:update`, `setting:referral-level:view`, `setting:referral-level:update`, `setting:customer-support:view`, `setting:customer-support:update`, `setting:log:view` |
| `support:manager` | 拆分后退役 | `setting:customer-support:view`, `setting:customer-support:update` |
| `customer:manager` | 拆分后退役 | `customer:view`, `customer:password:replace`, `customer:payment-password:reset`, `customer:status:update`, `customer:real-customer:update`, `customer:balance:add`, `customer:balance:deduct`, `customer:referral-tier:update`, `customer:referral-tier:automatic`, `customer:daily-earning-rate:update`, `customer:withdrawal-account:manage` |
| `finance:manager` | 拆分后退役 | `finance:payment-channel:view`, `finance:payment-channel:create`, `finance:payment-channel:update`, `finance:payment-bank:view`, `finance:payment-bank:create`, `finance:payment-bank:update`, `finance:payment-bank:import`, `finance:deposit-amount:view`, `finance:deposit-amount:create`, `finance:deposit-amount:update`, `finance:deposit-amount:remove`, `finance:withdrawal-amount:view`, `finance:withdrawal-amount:create`, `finance:withdrawal-amount:update`, `finance:withdrawal-amount:remove`, `finance:deposit:view`, `finance:deposit:evidence:view`, `finance:deposit:complete`, `finance:withdrawal:view`, `finance:withdrawal:evidence:view`, `finance:withdrawal:approve`, `finance:withdrawal:reject`, `finance:withdrawal:transfer`, `finance:withdrawal:transfer-acknowledged`, `finance:withdrawal:transfer-succeeded`, `finance:withdrawal:transfer-failed`, `finance:withdrawal:recipient`, `finance:withdrawal:terminate`, `finance:withdrawal:remark`, `finance:payment-transaction:view`, `customer-ledger:viewer` |
| `deposit:manager` | 拆分后退役 | `finance:deposit:view`, `finance:deposit:evidence:view`, `finance:deposit:complete` |
| `deposit:operator` | 拆分后退役 | `finance:deposit:view`, `finance:deposit:evidence:view`, `finance:deposit:complete`；允许新增页面必需的 `POST:/payment-channel/list` |
| `withdrawal:manager` | 拆分后退役 | `finance:withdrawal:view`, `finance:withdrawal:evidence:view`, `finance:withdrawal:approve`, `finance:withdrawal:reject`, `finance:withdrawal:transfer`, `finance:withdrawal:transfer-acknowledged`, `finance:withdrawal:transfer-succeeded`, `finance:withdrawal:transfer-failed`, `finance:withdrawal:recipient`, `finance:withdrawal:terminate`, `finance:withdrawal:remark` |
| `content:manager` | 拆分后退役 | `content:banner:view`, `content:banner:create`, `content:banner:update`, `content:banner:enable`, `content:banner:disable`, `content:banner:remove`, `content:news:view`, `content:news:create`, `content:news:update`, `content:news:enable`, `content:news:disable`, `content:news:view-count`, `content:news:remove`, `content:announcement:view`, `content:announcement:create`, `content:announcement:update`, `content:announcement:enable`, `content:announcement:disable`, `content:announcement:remove`, `content:about-us:view`, `content:about-us:update` |
| `market:manager` | 拆分后退役 | `market:category:view`, `market:category:create`, `market:category:update`, `market:category:remove`, `market:product:view`, `market:product:create`, `market:product:update`, `market:product:remove` |

不得创建以下上一版错误角色：

```text
system:administrator
business:administrator
operations:administrator
business:operator
migration:access-snapshot:*
```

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
- 空库首次部署在完整角色目录创建后，单独执行一次受控 bootstrap SQL，把 `rbac:manager` 授予 Default Admin，使其可以使用现有页面完成后续角色分配；
- bootstrap SQL 不属于可重复 current-schema 初始化，第二次执行必须拒绝；
- 后续移除 Default Admin 的 `rbac:manager` 是普通授权变更，重复初始化不得重新授予；
- 权限全部误删后的恢复属于显式、人工、可审计的 break-glass 运维流程，不通过日常初始化隐式恢复。

### 8.3 三个现有业务账号

- `qi176531`、`qi1767643`、`qi298743` 的用户名不得出现在 Role 定义或旧 Role 到新 Role 的映射表中；
- 已有数据库通过它们当前持有的旧 Role 自动得到对应 Capability Roles；
- 空库初始化若继续创建这些账号，只自动绑定 mandatory `admin`，由 Default Admin 后续分配业务能力；
- 重复初始化不得清除、恢复或替换它们的普通 Role 绑定。

## 9. 空库初始化设计

### 9.1 单一角色目录

新增最后执行的 `apps/server/deploy/sql/21_admin_capability_roles.sql`，作为 Admin 内置 Capability Role 目录及其 grants 的唯一权威来源。

- `02_admin.sql` 和 `08_customer.sql` 继续维护 `admin`、`customer` Baseline Roles；
- 其他部署 SQL 继续维护各自拥有的 Permission、Menu 和业务数据；
- `06`、`07`、`10`、`12`、`17`、`18`、`19`、`20` 不再创建粗粒度管理 Role，也不再绑定这些 Role；
- `20_admin_operations.sql` 可以继续创建现有 Admin User，但不得再维护其业务 Role 列表；
- `21_admin_capability_roles.sql` 在全部 Permission 和 Menu 已存在后创建并精确同步第 6 节角色矩阵。

### 9.2 重复执行规则

重复执行当前 schema 初始化时：

- 恢复缺失或逻辑删除的内置 Capability Role；
- 把内置 Capability Role 的 Permission/Menu grants 精确同步到第 6 节矩阵，删除多余 grants 并恢复缺失 grants；
- 保持 Custom Role 元数据及 grants 不变；
- 保持普通 Admin User 的非 baseline Role 绑定不变；
- 只恢复 mandatory `admin` Baseline Role，不恢复任何非 baseline Role；
- 不重新创建已退役的粗粒度 Role。

### 9.3 首次部署 bootstrap

新增独立的一次性 `apps/server/deploy/bootstrap/00_default_admin_rbac.sql`：

- 只允许在空库初始化已完成、尚无任何非 baseline Admin Role binding 时执行；
- 只给 Default Admin 增加 `rbac:manager`；
- 不授予任何 Customer、Finance、Content、Market、Setting、I18n、Image 或 Statistics Role；
- 不进入重复初始化脚本清单；
- 执行前后输出目标 RBAC Subject 与 Role code，第二次执行在持久写入前终止。

## 10. 一次性增量迁移

### 10.1 基线

迁移以生产兼容基线 `main@ec6156dd58bc95a1221231270b4c68e3c4c4646a` 为前置条件。迁移为一次性、非幂等脚本。

### 10.2 持久变更前预检

迁移必须在第一个持久写入前完成并输出：

- 当前数据库名和版本；
- 第 7 节全部旧 Role 的存在、`built_in` 状态和精确 Permission/Menu 指纹；
- 目标 Role code 冲突；
- active Role、Permission、Menu code/name 重复；
- 指向逻辑删除 Role、Permission、Menu 或 Subject 的 active 关系；
- 所有受影响 RBAC Subject 的旧 Effective Permission/Menu 集合；
- Custom Role 数量、名称、code、grant 数量和 active assignment 数量；
- Custom Role 名称中是否包含“员”，仅作为命名报告，不改变或阻断 Custom Role。

以下情况必须在持久写入前终止：

- 旧内置 Role grants 已偏离声明基线；
- 目标 code 已被不兼容 Role 占用；
- 存在无法解释的重复或 dangling active relation；
- 任一旧 Role 无法由第 7 节映射表达；
- 任一必要 Permission/Menu 缺失或被逻辑删除。

已知历史数据库可能把 `payment-channel:viewer` 标记为非 built-in；迁移按已知 Role code 和精确 grant 指纹识别它，不得把它误判为普通 Custom Role。

### 10.3 迁移算法

在同一 MySQL Session 和事务内：

1. 把所有受影响 RBAC Subject 的 Effective Permission/Menu 集合保存到临时表；
2. 创建或恢复第 6 节全部内置 Capability Roles；
3. 精确写入每个 Capability Role 的 Permission/Menu grants；
4. 按第 7 节的 `legacy_role_code -> capability_role_code` 映射处理所有 active `az_user_role`，不查询或匹配 username；
5. 保留 Baseline、保留角色、Custom Role 及其全部关系；
6. 解除所有 legacy Role active bindings；
7. 仅在 legacy Role 已无 active binding 后，逻辑删除其 grants 和 Role；
8. 重新计算每个受影响 Subject 的 Effective Permission/Menu；
9. 除第 10.4 节 allowlist 外，任一增加或减少都必须回滚；
10. 校验通过后提交事务。

禁止通过 `CASE username`、固定用户列表或用户权限签名生成目标角色。

### 10.4 允许的权限差异

本轮不新增接口或 Menu，因此：

- Effective Menu 必须完全相等；
- Effective Permission 默认必须完全相等；
- 旧 `deposit:operator` 持有者可因 `finance:deposit:view` 页面完整性新增 `POST:/payment-channel/list`；
- 旧 `customer:manager` 持有者可因 `customer:withdrawal-account:manage` 的 Payment Bank 选择依赖新增 `POST:/payment-bank/list`；
- 旧 `withdrawal:manager` 持有者可因 `finance:withdrawal:recipient` 的 Payment Bank 选择依赖新增 `POST:/payment-bank/list`；
- 上述新增仅在 Subject 原来没有通过其他 Role 获得相同 Permission 时形成实际 Effective Permission 差异；
- 不允许删除任何旧 Effective Permission；
- 若该 Subject 原本通过其他 Role 已拥有该 Permission，则其实际 Effective Permission 仍应完全相等。

### 10.5 Custom Role

- 不修改 Custom Role 的 code、name、remark、grants 或 assignments；
- 不尝试把 Custom Role 自动拆成 Capability Roles；
- 不自动生成 Custom snapshot Role；
- 若 Custom Role 直接引用将退役但并未删除的 Permission/Menu，不需要转换；本轮退役的是 Role，不是 Permission/Menu；
- 若 Custom Role 使用目标 Role code，迁移在预检阶段终止。

“名称不含员”是本次内置角色目录的强制规则。由于本轮明确不修改 Admin 校验逻辑，既有和未来 Custom Role 只接受命名提示，不通过 migration 擅自改名或阻断发布。

## 11. 测试与验收

### 11.1 Schema 矩阵

Schema 测试必须逐 Role 精确断言：

- Role code、name、按第 6 节规则生成的 remark、`built_in=1`；
- 完整 Permission code 集合；
- 完整 Menu name 集合；
- Action Role 已物化对应 View grants；
- 所有 Page Menu 均包含祖先闭包；
- 第 6 节全部内置 Role name 均不包含“员”；Custom Role 保持运营数据原样；
- 不存在第 7 节退役角色及四个上一版岗位角色；
- 不存在 `migration:access-snapshot:*`。

允许且必须说明 View/Action 包含关系；除本文声明的 View/Action、共享诊断依赖和第 6.1 节保留角色外，不得出现重复签名或未声明的 Role 包含关系。

### 11.2 用户与角色独立性

测试必须证明：

1. 一个测试 Admin User 可同时绑定 `customer:view` 和 `customer:status:update`；
2. 第二个测试 Admin User 可绑定同一个 `customer:view`；
3. 从第一个用户移除 `customer:status:update` 后：
   - 第一个用户仍能查看 Customer；
   - 第一个用户不能调用 `POST:/customer/status/update`；
   - 第二个用户的权限不变；
   - Role grants 本身不变；
4. `admin` Baseline Role 仍不可解除；
5. 调整普通角色只改变目标用户的 `az_user_role`。

### 11.3 客户提现账户场景

测试 Admin User 仅拥有 `admin` 与 `customer:withdrawal-account:manage` 时：

- 可以看到 Customer / CustomerList；
- 可以查询列表、详情和团队信息，这是当前 UI 的 View 边界；
- 可以打开客户提现账户操作；
- 可以查询当前提现账户；
- 可以查询 Payment Bank 和 Provider Bank Code 列表；
- 可以通过当前 upsert 接口创建或替换提现账户；
- 看不到 Payment Bank 管理页面；
- 无权调用 Payment Bank page/create/update/import；
- 无权执行客户密码、状态、余额、推荐等级、分类或收益率修改。

### 11.4 修改、状态与删除分离

至少验证：

- `content:banner:update` 可以查看和修改 Banner，但不能 enable、disable 或 remove；
- `content:banner:enable` 可以查看并启用，但不能 update、disable 或 remove；
- `content:banner:disable` 可以查看并禁用，但不能 update、enable 或 remove；
- `content:banner:remove` 可以查看并删除，但不能 update 或 enable/disable；
- `finance:payment-bank:update` 可以执行当前 update 接口支持的配置和 enabled 修改，但不能 create/import；
- `market:product:update` 可以执行当前 update 接口支持的 status 修改，但不能 create/remove。

### 11.5 迁移与重复初始化

- 从声明基线执行一次性 migration，逐 Subject 比较前后 Effective Permission/Menu；
- 仅允许第 10.4 节差异；
- 每个 legacy Role 的所有持有者按 Role code 映射，测试数据不得依赖 `qi*` 用户名；
- `payment-channel:viewer + 等效 Custom Role` 的 Subject 迁移成功，投影 Effective Permission 计入 Baseline、保留内置 Role、Custom Role 和 legacy-to-Capability 映射的完整并集；
- 仅持有 `payment-channel:viewer` 且迁移后没有其他来源提供 `POST:/payment-channel/list` 的 Subject，必须在第一个持久写入前被拒绝；
- migration 第二次执行必须在持久写入前拒绝；
- 重复执行完整当前 schema 初始化后，Custom Role、Custom grants 和普通 Admin User assignments 完全不变；
- 重复初始化只恢复 Default Admin 的 mandatory `admin`，不会恢复已解除的 `rbac:manager`；
- 首次部署 bootstrap 只授予一次 `rbac:manager`，第二次执行在持久写入前拒绝。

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
- Admin User 与 Role 保持多对多且可独立调整；
- 第 6 节全部角色矩阵被 SQL 和测试精确实现；
- 旧粗粒度 Role 已在全部绑定迁移后退役；
- 普通用户角色绑定不再被部署 SQL 覆盖；
- 客户提现账户场景可仅通过角色分配完成；
- 修改、状态管理和删除在现有独立接口范围内可分别分配；
- 共用修改接口没有被人为拆分；
- Custom Role 和普通 assignments 可跨重复初始化保留；
- Admin、gnilc-auth 和业务生产代码保持 `main@ec6156dd` 原样；
- 增量 SQL 已在生产等价基线副本上完整演练并通过回滚/校验流程。
