# 支付通道重构与 NekPay 接入计划

本文档记录支付通道重构与 NekPay 接入的实施计划、已确认需求、已明确边界和实施验证结果。核心需求与术语已经冻结；仍待确认的内容仅限必须通过 NekPay 测试环境观察的外部协议事实。

## 背景与目标

现有 Payment Provider 流程只覆盖充值收款。目标是将单向的充值通道提升为同时服务充值收款和提现转账的支付通道，并接入 NekPay 的代收、代付及异步回调协议。

系统已有上线版本，因此数据库交付必须同时覆盖：

- 已有数据库使用的、带日期的增量变更 SQL；
- 空库首次部署使用的当前结构 SQL，且不得依赖增量变更 SQL。

NekPay 协议事实以 [`docs/channel/nekpay`](channel/nekpay) 下的文档为准。

## 已确认的需求

### 术语与资源替换

1. `nv_deposit_channel` 重命名为 `nv_payment_channel`。
2. `Deposit Channel`、充值通道及对应代码资源统一替换为 `Payment Channel`、支付通道；不保留并行旧术语或旧资源入口。
3. `nv_withdrawal_bank` 重命名为 `nv_payment_bank`。
4. `Withdrawal Bank`、提现银行及对应代码资源统一替换为 `Payment Bank`、支付银行；`Payment Bank` 当前仍只用于提现转账。
5. `DepositChannelStrategy` 重构并替换为 `PaymentChannelStrategy`。

### Payment Channel 身份与配置

1. 一条 Payment Channel 表示一个 Provider 商户接入配置。
2. 同一条 Payment Channel 同时支持充值收款和提现转账，不把代收与代付拆成两条通道记录。
3. Payment Channel 新增 `provider`，规范术语为 Payment Provider（支付提供方），替换此前提出的 `type`。
4. 当前支持的 Payment Provider 只有 `nekpay`。
5. Payment Channel 新增 `providerChannelCode`，数据库字段为 `provider_channel_code`，替换此前提出的 `code`。
6. `provider` 和 `providerChannelCode` 都不能为空，并组成唯一键。
7. Provider Channel Code 对应 NekPay 的 `pay_type`。
8. Payment Channel 增加以下配置事实：

   - Merchant ID（商户号），数据库字段为 `mch_id`；
   - Provider Channel Code，即 NekPay `pay_type`；
   - 代收地址；
   - 代收密钥；
   - 代付地址；
   - 代付密钥。

9. `mch_id`、`provider`、`provider_channel_code`、代收地址、代收密钥、代付地址和代付密钥全部不能为空。
10. Payment Channel 缺少任意一项收款或转账配置时不得创建或更新，即使当前业务暂时只使用其中一个方向。
11. 旧的通用 `gateway` 和 `secret` 字段直接删除，不保留兼容字段。
12. Payment Channel 的布尔启用字段由 `status` 重命名为 `enabled`。
13. Payment Channel 只保留一个 Payment Channel Title，字段使用 `title`；旧 `name` 删除，Admin 与 Customer 共用同一标题。
14. Payment Channel 删除旧 `min_amount`、`max_amount`，不保存或校验 Collection/Transfer 的最小、最大金额，也不新增对应替代字段。
15. Payment Channel 的 `provider`、`providerChannelCode` 创建后不可修改；`title`、`mchId`、两套 Endpoint、Secret 和 `enabled` 可以修改。
16. Admin 运行时不提供 Payment Channel 物理删除，只允许禁用。
17. 禁用后禁止新建 Collection Payment Transaction，也禁止为 `APPROVED` Withdrawal 发起 Transfer；已发起 Collection、`TRANSFERRING` Withdrawal、Callback 和人工对账继续使用 Payment Transaction Snapshot。
18. 修改 Merchant ID、Endpoint、Secret 或 Title 只影响之后创建的 Payment Transaction，不改写历史快照。
19. 生产增量迁移一次性清空现有 `nv_deposit_channel` 数据后改造为 `nv_payment_channel`；不尝试从旧 Gateway/Code/Secret 推导新的完整双向配置。
20. 增量迁移与新部署 SQL 都不写入真实 Merchant ID、Endpoint 或 Secret，并删除 `Local Mock` 初始化数据；最终 Payment Channel 表初始为空。
21. 部署后由授权 Admin 使用只写 Secret 表单创建 `provider=nekpay`、`providerChannelCode=520` 的真实 Payment Channel；创建并启用前禁止新 Deposit 和 Transfer Initiation。
22. 迁移清空是一次性例外，运行时仍禁止物理删除 Payment Channel。

### Payment Bank

1. Payment Bank 具有 Payment Provider，字段和稳定值规则与 Payment Channel 的 `provider` 相同。
2. Payment Bank 具有 Provider Channel Code，Java/TypeScript 字段为 `providerChannelCode`，数据库字段为 `provider_channel_code`。
3. `nv_payment_bank.provider_channel_code` 不能为空且不设置单列唯一约束；它与 Payment Channel 的 Provider Channel Code 是同一个概念。
4. Payment Bank 还具有独有的 Bank Code，使用 `bankCode/bank_code`。
5. Payment Bank 使用 `(provider, provider_channel_code, bank_code)` 复合唯一键；`provider_channel_code`、`bank_code` 均不设置单列唯一约束，相同 Bank Code 可以存在于不同 Payment Channel 下。
6. 迁移时删除 Payment Bank 原有数据。
7. 使用 [`二、尼日利亚银行名称编码.xls`](channel/nekpay/二、尼日利亚银行名称编码.xls) 中的数据重新生成基础数据 SQL；当前全部记录使用 `provider=nekpay`、`providerChannelCode=520`。
8. Withdrawal Account 通过 Payment Bank ID 引用 Payment Bank。
9. Bank Account Identity 由 Payment Bank ID 与 Account Number 组成；相同 Account Number 位于不同 Payment Bank 路由下时属于不同身份。
10. Payment Bank 的布尔启用字段由 `status` 重命名为 `enabled`。
11. Payment Bank 的 `provider`、`providerChannelCode`、`bankCode` 创建后不可修改；只有 `name`、`enabled` 可修改。路由变化时创建新记录并禁用旧记录。
12. Admin 运行时不提供 Payment Bank 物理删除；本次迁移清空旧数据是一次性例外。
13. Payment Bank 禁用后，不允许新建关联 Withdrawal Account或使用已有账户提交新 Withdrawal；已经提交的 `PENDING/APPROVED/TRANSFERRING` Withdrawal 不再查询当前 Payment Bank，继续使用自身或 Payment Transaction Snapshot。
14. Payment Bank 后续禁用或改名不得回写任何 Withdrawal 或 Payment Transaction 历史快照。
15. 生产增量迁移物理清空全部 `nv_withdrawal_account`，不尝试从旧 Bank Code 映射到新 Payment Bank ID；Customer 上线后必须重新绑定 Withdrawal Account。该删除只能从数据库备份恢复。
16. `nv_withdrawal` 全部保留，不增加 `payment_bank_id`，并删除失效的 `withdrawal_account_id`；Withdrawal 自身保存 `provider`、`provider_channel_code`、`bank_code`、`bank_name`、`account_holder`、`account_number` 快照。
17. 存量 Withdrawal 保留银行与账户快照，并统一补充 `provider=nekpay`、`provider_channel_code=520`；Transfer Initiation 使用这些快照事实，不依赖已清空的 Withdrawal Account 或当前 Payment Bank。

### Payment Channel Strategy

1. 接口名称固定为 `PaymentChannelStrategy`，NekPay 实现为 `NekPayPaymentChannelStrategy`，注册表为 `PaymentChannelStrategyRegistry`。
2. Strategy 使用 `PaymentProvider provider()` 声明协议身份，并由注册表按 Provider 唯一选择。
3. Payment Channel Strategy 同时提供收款和转账两套协议能力。
4. 收款请求、收款结果、转账请求和转账结果使用独立且明确的传输数据类型。
5. Strategy 的收款和转账方法不得接收 `DepositBo`、`WithdrawalBo`、`PaymentTransactionBo` 等业务持久化实体。
6. 公共传输类型只包含支付 Provider 真正需要的稳定业务事实；NekPay 固定值、签名字段名和协议字段映射由 NekPay Strategy 内部拥有。
7. Strategy 由 Payment Provider 决定，不把 Provider Channel Code 当作 Strategy 身份。
8. 回调入口必须把原始 `HttpServletRequest` 和 `HttpServletResponse` 交给 Strategy。
9. 通用回调分发层不得提前假定请求载荷是 JSON、表单、Query 参数或文件流；具体读取方式由对应 Strategy 决定。
10. Collection/Transfer Callback URL 分别携带本地 `transactionNo` 路径参数。Controller 将其作为不可信查询输入加载本地 Payment Transaction，校验回调端点与 `operation` 一致，再使用 Snapshot 中可信的 `provider` 选择 Strategy。
11. Strategy 选择发生在验签之前；选中后由 Strategy 读取 Callback Payload、验签，并校验载荷中的商户交易号与路径 `transactionNo` 一致。
12. Callback Payload 中的任何字段都不参与 Strategy 选择；不得只通过非单列唯一的 Provider Channel Code 查询通道或路由 Strategy。
13. Collection Initiation 通过显式 `paymentChannelId` 加载 Payment Channel；Transfer Initiation 通过 Withdrawal Snapshot 的 `provider + providerChannelCode` 加载当前启用 Payment Channel，不查询当前 Payment Bank。
14. 该安全与扩展边界记录于 [ADR-0024](adr/0024-route-provider-callbacks-through-payment-transaction-snapshots.md)。
15. `CollectionChannelConfig` 与 `TransferChannelConfig` 都只包含 `String mchId`、`String providerChannelCode`、`URI endpoint`、`String secret`；它们来自 Payment Transaction Snapshot，不接收 Payment Channel BO。
16. `CollectionInitiationRequest` 包含 `CollectionChannelConfig config`、`String transactionNo`、`BigDecimal amount`、`Instant initiatedAt`、`URI callbackUrl`、`URI redirectUrl`、必填 `String description`。
17. `TransferInitiationRequest` 包含 `TransferChannelConfig config`、`String transactionNo`、`BigDecimal amount`、`Instant initiatedAt`、`URI callbackUrl`、可空 `String description`、`TransferRecipient recipient`。
18. `TransferRecipient` 包含 `bankCode`、`accountHolder`、`accountNumber`；两种 Callback URL 都由后端生成，Collection Redirect URL 经业务层白名单校验后传入。
19. `CollectionInitiationResult` 包含 `URI checkoutUrl`、`String providerTransactionNo`；`TransferInitiationResult` 包含 `TransferInitiationStatus status`、可空 `String providerTransactionNo`、可空 `String errorMessage`。
20. `PaymentChannelStrategy` 使用 `provider()`、`initiateCollection(CollectionInitiationRequest)`、`initiateTransfer(TransferInitiationRequest)`，以及接收专用 Callback Context 和原始 Servlet request/response 的两种 Callback 方法。
21. NekPay `version/sign_type`、Collection 固定 `bank_code=NGR044`、协议字段名、表单签名和响应回显校验都由 `NekPayPaymentChannelStrategy` 内部拥有。
22. `CollectionCallbackContext` 包含 `CollectionChannelConfig config`、`transactionNo`、`amount`、`initiatedAt`、可空 `providerTransactionNo`；`TransferCallbackContext` 使用对应 Transfer Config 和相同四项预期交易事实。
23. Callback Context 从本地 Payment Transaction Snapshot 构造，用于 Merchant ID、Secret、交易号、金额、发起时间和已有 Provider Transaction Number 校验，不传入任何业务 BO。
24. 已有 `providerTransactionNo` 必须与 Callback 一致；同步阶段未取得时允许 Context 为空，并由第一次验签成功且业务应用成功的 Callback 补充。
25. `CollectionCallback` 只包含 `transactionNo`、`providerTransactionNo`、`collectionAmount`、`collectedAmount`、`CollectionOutcome outcome`；Collection Outcome 当前只有 `SUCCEEDED`。
26. `TransferCallback` 只包含 `transactionNo`、`providerTransactionNo`、`amount`、`TransferOutcome outcome`；Transfer Outcome 使用 `SUCCEEDED | FAILED`，NekPay 失败和拒绝都映射 `FAILED`。
27. Merchant ID、签名、Provider 时间和原始协议字段只用于 Strategy 校验，不进入业务 Callback DTO。

### NekPay 协议边界

1. 代收与代付使用彼此独立的地址和密钥。
2. NekPay 代收使用 Provider Channel Code 作为 `pay_type`。
3. NekPay 代付同步 `respCode=SUCCESS` 只表示请求已被接收，不表示 Transfer 成功。
4. Transfer 最终结果必须以通过验签的异步通知为准。
5. NekPay 回调成功确认响应为小写纯文本 `success`。
6. 签名必须遵循 NekPay 文档规定的非空字段、字段名排除规则、ASCII 排序和 MD5 小写结果。

### Withdrawal Transfer 生命周期

1. Withdrawal 可以从 `PENDING` 或 `APPROVED` 人工驳回进入 `REJECTED`；发起 Transfer 后的分支为 `TRANSFERRING -> PAID | TRANSFER_FAILED`。
2. `TRANSFERRING` 表示已经发起 Transfer、正在等待最终 Transfer Callback；Provider 同步受理不等于 `PAID`。
3. Withdrawal 新增可空字段 `errorMsg/error_msg`，只记录最近一次 Transfer Initiation 经过脱敏的错误原因；不记录 Transfer Callback 报告的最终失败。
4. 原子抢占 `TRANSFERRING` 之前的本地 Transfer Initiation 校验错误使 Withdrawal 保持 `APPROVED`、写入 `errorMsg`，并允许 Admin 重试。
5. Provider 同步受理时，Withdrawal 进入 `TRANSFERRING` 并清空旧 `errorMsg`。
6. Provider 同步 `respCode=FAIL`、网络超时等发起结果不确定时，Withdrawal 进入 `TRANSFERRING`，`errorMsg` 记录“发起结果待确认”及脱敏原因；在回调或人工对账前禁止直接重新发起。
7. `errorMsg` 只向 Admin 展示，不向 Mobile 暴露；不得包含堆栈、密钥、签名或完整 Provider 原始响应。
8. Withdrawal 审核和 Transfer Initiation 是两个独立 Admin 动作：审核通过只执行 `PENDING -> APPROVED`；Admin 之后对 `APPROVED` 的 Withdrawal 点击“发起打款”才调用 `initiateTransfer(...)`。
9. 审核通过不得自动调用 Provider，也不得直接进入 `TRANSFERRING`。
10. Provider 最终报告 Transfer 失败或拒绝时，Withdrawal 进入最终状态 `TRANSFER_FAILED`；Admin 审核拒绝仍使用独立最终状态 `REJECTED`。
11. `REJECTED`、`PAID`、`TRANSFER_FAILED` 是 Withdrawal 的三个最终状态，每笔 Withdrawal 必须通过回调或人工对账最终收敛到其中之一。
12. 禁止 `TRANSFERRING -> REJECTED`：NekPay 未提供取消或状态查询接口，直接驳回可能在实际到账后错误释放占款。
13. Admin 只有在 NekPay 商户后台等外部对账明确确认 Transfer 失败或被拒绝后，才能对 `TRANSFERRING` 执行“确认转账失败”并进入 `TRANSFER_FAILED`；结果无法确认时继续保持 `TRANSFERRING`。
14. Withdrawal 进入 `REJECTED` 或 `TRANSFER_FAILED` 时，一次性释放完整 Withdrawal Hold：返还完整申请金额、追加 `WITHDRAWAL_RELEASE` 账本、不增加 Customer Withdrawal Total。
15. 状态转换、余额返还和账本追加必须在同一数据库事务中幂等完成。
16. `REJECTED` 或 `TRANSFER_FAILED` 的 Withdrawal 不得再次发起 Transfer；Customer 如需继续提现，应使用释放后的余额创建新的 Withdrawal。
17. 一笔 Withdrawal 最多对应一笔 `operation=TRANSFER` 的 Payment Transaction，不另建 `TransferAttempt` 表或实体；数据库通过 `(type, ref_id)` 唯一约束保证一笔业务记录最多一笔 Payment Transaction。
18. Admin 首次执行“发起打款”时先完成本地请求校验，再创建 Payment Transaction 并冻结执行配置与收款账户事实；已存在 Payment Transaction 时，HTTP 请求发出前的本地错误不得更换 Payment Transaction Number。
19. 请求一旦可能到达 Provider，该 Withdrawal 不得创建第二笔 Payment Transaction，也不得换用新的 Payment Transaction Number 重试。
20. Payment Transaction Status 共享 `IN_PROGRESS`、`COMPLETED`、`FAILED`、`CLOSED`：前三者供 Collection/Transfer 使用，`CLOSED` 只用于本地关闭或超时的 Collection。
21. Transfer 状态配对固定为 `APPROVED + IN_PROGRESS`（发出前可复用原交易号）、`TRANSFERRING + IN_PROGRESS`（可能已到达 Provider，禁止重试）、`PAID + COMPLETED`、`TRANSFER_FAILED + FAILED`。
22. 删除旧 `markPaid`、`markBatchPaid` API、权限和按钮，不允许 `APPROVED -> PAID` 旁路，也不提供批量人工成功或失败。
23. 仅对 `TRANSFERRING` 提供单笔 `confirmTransferSucceeded(id, reason)` 与 `confirmTransferFailed(id, reason)`：前者复用 `WithdrawalCompletionService`，后者执行 `TRANSFER_FAILED + FAILED` 及 Withdrawal Release。
24. 两个人工对账动作都要求原因并记录 Admin、操作时间和处理来源 `ADMIN`；Provider 回调来源为 `PROVIDER`。人工对账仅用于长期无明确回调且已经完成外部核实的交易。
25. 重复发起 Collection 或 Transfer 必须复用原 Payment Transaction Number；NekPay 分别通过 `mch_order_no`、`mch_transferId` 拒绝重复交易号，禁止换新号绕过防重。
26. 本地唯一约束、条件状态更新和行锁负责业务幂等；Provider 交易号防重是第二道保护。同步“交易号重复”只说明原请求可能已经建立，不是最终业务失败。
27. Transfer Initiation 在 `APPROVED` 完成本地参数、Payment Bank、Payment Channel 和 Snapshot 校验并创建或复用 Payment Transaction；条件更新 `APPROVED -> TRANSFERRING` 是唯一 Provider 调用权的原子抢占。
28. 只有抢占成功的线程可以调用 `initiateTransfer(...)`；状态事务提交后才执行 Provider HTTP，禁止在数据库事务中等待外部 I/O。
29. 抢占后的同步失败、超时或进程异常都保持 `TRANSFERRING` 并写入脱敏 `errorMsg`；只有抢占前的本地错误保持 `APPROVED`。
30. Callback 可以早于同步响应完成；后到的同步处理必须使用条件更新，禁止覆盖 `PAID/TRANSFER_FAILED`。
31. `PAID` 与 `TRANSFER_FAILED` 互斥且都是最终状态，二者不能互相转换；`TRANSFER_FAILED` 已释放占款后的矛盾迟到通知进入人工资金异常处理。
32. Transfer 发起时序和并发边界记录于 [ADR-0026](adr/0026-claim-transfer-initiation-before-provider-io.md)。

## 已明确的设计边界

### 规范术语

- Deposit（充值）是 Customer 请求增加资金的业务记录及其生命周期。
- Collection（收款）是 Payment Provider 为 Deposit 接收外部资金的执行过程。
- Collection Initiation（发起收款）使用 `initiateCollection(...)`，只表示向 Provider 提交 Collection 请求，不表示收款成功。
- Collection Initiation 的传输类型使用 `CollectionInitiationRequest` 和 `CollectionInitiationResult`。
- `CollectionInitiationResult` 只包含 `checkoutUrl`、`providerTransactionNo`，不设置同步状态枚举；只有 NekPay `respCode=SUCCESS`、`tradeResult=1` 且签名与回显交易事实全部校验通过时才返回。
- NekPay `payInfo` 映射 `checkoutUrl`，`orderNo` 映射 `providerTransactionNo`。`respCode=FAIL`、响应无效或网络超时使 Payment Transaction 进入 `CLOSED`、Deposit 进入 `CANCELLED`。
- Customer 可以创建新的 Deposit 和 Payment Transaction，不得给原 Payment Transaction 换号重试；原请求若实际被 Provider 接收，迟到的验签成功回调仍允许 `CLOSED -> COMPLETED`、`CANCELLED -> PAID`。
- 已保存 Checkout URL 时，“继续支付”只返回原 URL，不重复调用 Provider。
- Collection Description（收款说明）使用 `description`，由 Deposit 边界确定性生成 `Deposit {transactionNo}`，并由 NekPay Strategy 映射为必填 `goods_name`；公共接口不使用 `goodsName/productName/subject`。
- Collection Amount（收款金额）使用 `CollectionInitiationRequest.amount`，来源为 Deposit Principal，不包含 Deposit Gift 或 Deposit Credit。
- Collection Callback 中，`collectionAmount` 表示原始 Collection Amount并映射 NekPay `oriAmount`；`collectedAmount` 表示 Provider 实际已收金额并映射 `amount`。公共接口不使用 `originalAmount/actualAmount/paidAmount`。
- Collection Callback 的 `collectionAmount`、`collectedAmount` 都必须与 Payment Transaction Amount 数值相等；Transfer Callback `amount` 也必须相等。使用 `BigDecimal.compareTo(...) == 0`，不比较字符串小数位形式。
- 少付、多付、原始金额不一致或 Transfer Amount 不一致统一记录 `ProviderCallbackLogResult.INVALID`、告警并返回 `400 failure`；不支持部分/超额收款、部分转账，也不调整业务金额、余额或手续费。
- Checkout URL（收银台 URL）是 Collection Initiation 返回、供 Customer 完成付款的 Provider 地址，使用 `checkoutUrl/checkout_url`；旧 `payUrl/pay_url` 删除。
- Collection Redirect URL（收款重定向 URL）是 Checkout 后 Provider 将 Customer 浏览器跳回 Mobile 的地址；`CollectionInitiationRequest` 内使用 `redirectUrl`，通用 Payment Transaction 使用 `collectionRedirectUrl/collection_redirect_url`，NekPay 映射为 `page_url`。
- Checkout URL、Collection Redirect URL 与 Collection Callback URL 是三个不同地址，不得混用。
- 一笔 Deposit 通过 Payment Channel 发起 Collection；Collection 成功回调后完成 Deposit。
- “代收”只用于引用 NekPay 原始文档，不作为项目代码、API 或领域文档中的规范术语。
- 不使用含义不明确的 `Payment` 代替 Deposit 或 Collection。
- Payment Transaction（支付交易）是 Collection 与 Transfer 共用的 Provider 交易载体，不是 Collection 的别名。
- Payment Transaction 为 Deposit 承载 Collection，并为 Withdrawal 承载 Transfer；它与两种业务记录都不同。
- 每笔 Deposit 最多对应一笔 `COLLECTION` Payment Transaction，每笔 Withdrawal 最多对应一笔 `TRANSFER` Payment Transaction；Payment Transaction 已表达一次 Provider 操作，不另建 Transfer Attempt。
- Payment Transaction Amount（支付交易金额）统一使用 `amount`；`operation = COLLECTION` 时它是 Collection Amount 的快照，`operation = TRANSFER` 时它是 Transfer Amount 的快照，不使用 `tradeAmount/providerAmount`。
- Payment Transaction ID 使用数据库主键 `id`。
- Payment Transaction Type 使用字段 `type/type` 和值 `DEPOSIT | WITHDRAWAL`，表示所属业务资源；Payment Transaction Reference 使用 `refId/ref_id`，并以 `(type, ref_id)` 唯一。
- Payment Operation 保留完整字段名 `operation/operation` 和值 `COLLECTION | TRANSFER`，不缩写为 `opt`；当前强制映射 `DEPOSIT -> COLLECTION`、`WITHDRAWAL -> TRANSFER`。
- `nv_payment_transaction` 不设置 `deposit_id/withdrawal_id`，因此无法建立业务表外键；应用层负责校验引用存在且类型匹配，数据库负责映射检查、组合唯一和交易号唯一。
- Payment Transaction Number（支付交易号）是 Novum 生成的全局唯一、不可变商户交易号，使用 `transactionNo/transaction_no`；Collection 映射为 NekPay `mch_order_no`，Transfer 映射为 `mch_transferId`。
- 重复发起始终复用原 Payment Transaction Number；本地负责幂等业务效果，Provider 负责交易号防重，重复交易号同步响应不作为最终 Provider Outcome。
- Provider Transaction Number（提供方交易号）使用 `providerTransactionNo/provider_transaction_no`；NekPay Collection 映射 `orderNo`，Transfer 映射 `tradeNo`。
- 旧 `txnId/txn_id` 命名删除，不作为 Payment Transaction Number 的别名保留。
- Initiated At（发起时间）使用 `Instant initiatedAt` 和 `initiated_at`；Collection 映射为 NekPay `order_date`，Transfer 映射为 `apply_date`，公共接口不使用 `orderDate/applyDate/requestedAt`。
- Payment Transaction 创建时使用 `clock.instant().truncatedTo(ChronoUnit.SECONDS)`；NekPay 同步响应和 Callback 的 `orderDate/applyDate` 按当前 UTC 临时规则解析后必须与 Snapshot `initiatedAt` 完全相等，不设置秒级容差。
- 真实联调若确认其他 Provider 时区，只修改 NekPay Strategy 的显式 ZoneId 与测试，不改变数据库 UTC Instant、整秒精度或相等规则。
- Collection Callback（收款回调，异步）与 Transfer Callback（转账回调，异步）是两个独立的 Provider 通知概念。
- Collection Outcome 与 Transfer Outcome 分别表示 Provider 报告的两类交易结果。
- 代码分别使用 `CollectionCallback/handleCollectionCallback` 和 `TransferCallback/handleTransferCallback`；`Callback` 已表达异步通知，代码名称不追加 `Async`。
- 不使用 Payment Callback 作为两者的领域统称；“代收回调”“代付回调”只用于 NekPay 文档映射。
- Provider Callback Log（提供方回调日志）是 Collection Callback 与 Transfer Callback 共用的仅追加诊断资源，建议表名为 `nv_provider_callback_log`。
- 每次 Provider HTTP 回调投递产生一条 Provider Callback Log，并通过所属 Payment Transaction 的 `operation` 区分回调种类；旧 Payment Callback Log 术语删除。
- Callback Payload（回调载荷）使用 `payload`，当前只表示 Strategy 实际读取并用于解析、验签的 Query、Form、JSON 或文本输入；二进制和文件流不在本次实现与日志范围内，旧 `rawBody` 字段删除。
- Provider Callback Log 的 `payload` 最多记录 64 KiB UTF-8 文本：Query/Form 由 Strategy 生成保留多值字段的稳定文本表示，JSON/文本记录 Strategy 实际读取的原始文本；超限截断并设置 `truncated=true`，同时记录 `contentType/content_type`。
- Strategy 按 Provider 协议对签名、账户号等敏感字段脱敏，Secret 永不进入 Callback Payload；日志按每次 HTTP 投递仅追加且禁止更新、删除。
- 只有路径 `transactionNo` 格式合法、能够关联真实 Payment Transaction 且 Callback 端点与 `operation` 匹配时，才创建 Provider Callback Log；其 `paymentTransactionId/payment_transaction_id` 始终非空。
- 对已关联交易的验签失败、字段错误、重复通知和本地处理结果都分别追加日志；非法格式、未知交易或端点-operation 不匹配只写受限应用安全日志，不写业务 Callback Log，避免公网随机请求填充数据库。
- Callback Processing Result 使用 `CallbackProcessingResult`，只描述 Novum 对已验签回调的本地业务处理结果；不使用旧 `PaymentCallbackResult` 同时表达 Provider Outcome 和本地处理结果。
- `CallbackProcessingResult` 只由已收到验签对象的业务 Processor 返回，固定值为 `APPLIED | DUPLICATE | OUTCOME_CONFLICT`；验签失败不属于该枚举，本地异常直接抛出并回滚。
- Provider Callback Log 使用独立 `ProviderCallbackLogResult`：`APPLIED | DUPLICATE | INVALID | OUTCOME_CONFLICT | PROCESSING_FAILED`。解析、字段、验签或交易事实校验失败统一为 `INVALID`；本地异常或事务回滚为 `PROCESSING_FAILED`。
- 具体失败原因使用有界、脱敏的 `message`，不为每种原因扩展日志结果枚举。
- Callback Acknowledgement（回调确认）是 Strategy 在本地处理完成后直接写入 `HttpServletResponse` 的 Provider 协议响应，不持久化，也不是 Outcome 或 Callback Processing Result；NekPay 成功确认是小写纯文本 `success`。
- NekPay Callback 只有在本地事务成功应用，或完全相同的重复回调与本地对应终态一致时，才返回 HTTP `200`、`text/plain`、小写 `success`。
- 验签失败、必填字段错误、Merchant ID/Payment Transaction Number/Amount 不匹配返回 `400 failure`；事务回滚或可重试内部错误返回 `500 failure`；未知路径 `transactionNo` 由 Controller 返回 `404 failure` 且不进入 Strategy。
- Strategy 只能在本地事务提交成功后写出成功 ACK，并负责 Provider 特定响应格式；失败响应统一使用纯文本小写 `failure`。
- 本地 `PAID` 后收到失败 Outcome，或 `TRANSFER_FAILED` 后收到成功 Outcome，属于终态冲突：不得修改业务状态、余额、账本或累计金额；Provider Callback Log 记录 `OUTCOME_CONFLICT`，触发高优先级告警并返回 `409 failure`。
- 终态冲突不能通过普通 Callback Processor 自动纠正；需要资金补偿时进入本次范围之外的独立人工事故处理。
- Provider HTTP 层使用 `handleCollectionCallback(...)` 与 `handleTransferCallback(...)`；业务端口使用 `CollectionCallbackProcessor.process(...)` 与 `TransferCallbackProcessor.process(...)`，返回 `CallbackProcessingResult`。`handle` 与 `process` 不跨层混用。
- Processor 接收的数据类型直接使用 `CollectionCallback` 与 `TransferCallback`，不增加 `Verified` 前缀；Strategy 只有在完成验签和必要协议字段校验后才能构造这两种对象。
- Payment Operation（支付操作）表示 Payment Transaction 承载的 Provider 操作，当前只有 `COLLECTION` 和 `TRANSFER`。
- Payment Transaction Type 表示关联的业务资源，当前只有 `DEPOSIT` 和 `WITHDRAWAL`；它与 Payment Operation 是两套不同分类。
- Payment Provider 选择 Provider 协议；Payment Operation 选择同一 Strategy 中的收款或转账行为。
- Payment Transaction Status、Deposit Status 与 Withdrawal Status 分属三个独立状态机，不共用枚举或直接互相赋值。
- Payment Transaction Status 使用 `IN_PROGRESS`、`COMPLETED`、`FAILED`、`CLOSED`；`CLOSED` 只用于 Collection，且迟到的成功回调仍可进入 `COMPLETED`。不新增 `PENDING/PROCESSING/SUCCEEDED` 等近义状态。
- Withdrawal Status 新增 `TRANSFERRING` 与 `TRANSFER_FAILED`；`PENDING/APPROVED` 可以人工进入 `REJECTED`，`TRANSFERRING` 只能最终进入 `PAID` 或 `TRANSFER_FAILED`，不使用含义过宽的 `PROCESSING/ERROR/EXCEPTION` 代替。
- Collection/Transfer 的最终结果可以触发 Deposit/Withdrawal 状态转换，但 Provider 交易状态本身不是业务记录状态。
- Payment Channel 与 Payment Bank 的二态配置字段统一使用 `enabled`；`status` 只用于 Payment Transaction、Deposit、Withdrawal 等多状态生命周期资源。
- Payment Channel 的 Provider 与 Provider Channel Code 是不可变路由身份；运行时只禁用、不物理删除，Merchant ID、Endpoint、Secret 和 Title 的修改只影响新交易。
- Withdrawal（提现）是 Customer 请求从余额中移出资金的业务记录及其生命周期。
- Transfer（转账）是 Provider 将 Withdrawal 资金发送至银行账户的执行过程，由 Payment Operation 为 `TRANSFER` 的 Payment Transaction 承载。
- Transfer Initiation（发起转账）使用 `initiateTransfer(...)`，只表示向 Provider 提交 Transfer 请求，不表示转账成功。
- Transfer Initiation 的传输类型使用 `TransferInitiationRequest` 和 `TransferInitiationResult`。
- `TransferInitiationResult` 使用 `TransferInitiationStatus status`、可空 `providerTransactionNo`、可空 `errorMessage`；Status 只有 `ACCEPTED | UNCERTAIN`，不提供同步 `SUCCEEDED/FAILED`。
- NekPay `respCode=SUCCESS` 映射 `ACCEPTED` 并保存 `tradeNo`；`respCode=FAIL` 映射 `UNCERTAIN` 并携带脱敏 `errorMessage`；网络超时和响应解析异常由上层按 `UNCERTAIN` 处理。
- `TransferInitiationResult` 绝不产生最终 `TRANSFER_FAILED`，最终失败只来自验签回调或人工对账。
- Transfer Description（转账说明）使用 `description`，由 Withdrawal 边界确定性生成 `Withdrawal {transactionNo}`，并由 NekPay Strategy 映射为参与签名的 `remark`。
- Collection/Transfer Description 都使用 ASCII，不接收 Customer 或 Admin 输入；同一 Payment Transaction 重试时值保持不变。Withdrawal 内部 `remark` 绝不发送给 Provider。
- Transfer Amount（转账金额）使用 `TransferInitiationRequest.amount`，来源为 Withdrawal Net Amount，不包含 Withdrawal Fee，也不使用原始 Withdrawal 申请金额。
- Transfer Recipient（转账收款方）使用 `TransferRecipient`，字段为 `bankCode`、`accountHolder`、`accountNumber`；NekPay 分别映射为 `bank_code`、`receive_name`、`receive_account`。
- `TransferInitiationRequest` 接收 `TransferRecipient`，不接收 Withdrawal Account BO；旧 `TransferBeneficiary`、`holder` 和 `receiver` 命名删除。
- Withdrawal Remark（提现备注）是 Withdrawal 上的 Admin 内部字段，使用 `remark`，由旧 `adminRemark` 重命名而来；它与 Transfer Description 严格分离，绝不发送给 Provider。
- Withdrawal Completion（提现完成）是由已验签成功的 Transfer Callback，或经外部核实后的单笔 Admin Transfer Reconciliation 触发的一次性幂等业务转换，使用 `WithdrawalCompletionService.complete(...)`；旧 `markPaid/markWithdrawalPaid` 命名删除。
- Admin 只允许对 `TRANSFERRING` 单笔执行 `confirmTransferSucceeded(id, reason)` 或 `confirmTransferFailed(id, reason)`；不保留批量人工完成或从 `APPROVED` 直接标记 `PAID` 的旁路。
- 一笔 Withdrawal 通过 Payment Channel 发起 Transfer；验签成功的最终 Transfer 回调完成 Withdrawal。
- “代付”只用于引用 NekPay 原始文档，不作为项目代码、API 或领域文档中的规范术语。
- `Payout（打款）` 不作为独立领域概念；代码、API、数据库和领域文档统一使用 Transfer。
- Admin 中文按钮可以显示“发起打款”，但它只是 `initiateTransfer` 的本地化文案，不产生 Payout 资源、状态或服务。
- Payment Channel Strategy 的出站动作不使用 `pay/payout/collect/transfer/createPayment/markPaid` 等可能表达已完成或含义不完整的方法名。
- Initiation Result 只表示同步发起结果，不命名为 `CollectionSuccess`、`TransferSuccess` 或含义宽泛的 `PaymentResult`。
- Merchant ID（商户号）是规范领域术语；Java/TypeScript 字段使用 `mchId`，数据库字段使用 `mch_id`，NekPay Strategy 组装协议请求时使用 `mch_id`。
- Payment Provider（支付提供方）使用 `provider`，当前值只有 `nekpay`；它替换 Payment Channel Type。
- Java 类型使用 `PaymentProvider`，枚举常量为 `NEKPAY`；数据库和 JSON 稳定值为 `nekpay`，TypeScript 从 `['nekpay'] as const` 派生，Admin 展示名称由本地化提供。
- Provider Channel Code（提供方通道编码）使用 `providerChannelCode/provider_channel_code`，由 Payment Channel 和 Payment Bank 共享；对于 NekPay，它对应 `pay_type`。
- Payment Channel Title（支付通道标题）使用 `title`，同时用于 Customer 与 Admin；不保留 `name/displayName/internalName` 等第二名称。
- Payment Channel 是 Admin 当前可修改的配置资源；Payment Channel Snapshot 是创建 Payment Transaction 时冻结、供后续 Initiation、Callback 和历史记录使用的不可变副本。
- Strategy 使用从 Snapshot 提取的 `CollectionChannelConfig` 与 `TransferChannelConfig`；不使用 `Configuration` 后缀、`ChannelAccess`、`ChannelRef` 或 Payment Channel BO。
- Payment Transaction Snapshot 使用 `paymentChannelId/payment_channel_id`、`channelTitle/channel_title`、`provider/provider`、`providerChannelCode/provider_channel_code`、`mchId/mch_id`、`endpoint/endpoint`、`secret/secret`。
- `endpoint`、`secret` 的具体含义由 `operation` 限定：Collection 只复制 Collection Endpoint/Secret，Transfer 只复制 Transfer Endpoint/Secret；不使用 `operationEndpoint/operation_endpoint` 或 `operationSecret/operation_secret` 术语和字段。
- 一笔 Payment Transaction 不复制另一种 Payment Operation 的 Endpoint 或 Secret，后续 Initiation 与 Callback 不读取当前 Payment Channel 配置。
- Bank Code（银行编码）是 Payment Bank 独有的 Provider 银行路由编码，与 Provider Channel Code 不同。
- Bank Name（银行名称）在 Payment Bank 内使用 `name`；进入 Payment Transaction 或 Withdrawal 快照时使用 `bankName/bank_name`。
- Payment Bank（支付银行）是归属于 `provider + providerChannelCode` 所标识 Payment Channel 的银行路由配置，不是现实银行机构主数据。
- Payment Bank 自身由 Payment Bank ID 唯一标识；Bank Code 只是提交给 Provider 的路由值。
- 同一家现实银行可以在不同 Payment Channel 下形成多条 Payment Bank。
- Payment Bank 以 `(provider, providerChannelCode, bankCode)` 唯一；Provider Channel Code 与 Bank Code 单列均不唯一。
- Payment Bank 路由身份 `provider + providerChannelCode + bankCode` 创建后不可修改；运行时只禁用、不物理删除，只有名称和启用状态可变。
- Payment Bank 的启用状态只约束 Withdrawal Account 绑定和新 Withdrawal 提交；Withdrawal 提交后使用自身完整路由与收款方快照，不再受 Payment Bank 后续状态或名称影响。
- Bank Account Identity（银行账户身份）由 Payment Bank ID 与 Account Number 组成，不由 Provider Channel Code 或 Bank Code 拼装。
- 不同 Payment Bank 路由下的相同 Account Number 可以形成不同 Withdrawal Account。
- Collection Endpoint（收款地址）使用 `collectionEndpoint/collection_endpoint`。
- Collection Secret（收款密钥）使用 `collectionSecret/collection_secret`，只用于 Collection。
- Transfer Endpoint（转账地址）使用 `transferEndpoint/transfer_endpoint`。
- Transfer Secret（转账密钥）使用 `transferSecret/transfer_secret`，只用于 Transfer。
- 旧 `Gateway` 术语和字段随旧 `gateway` 一并移除，不作为 Endpoint 的别名保留。
- Payment Channel 的 Collection/Transfer Endpoint 必须是无 user-info、无 fragment 的绝对 HTTPS URI；不得使用相对地址或默认补全。Provider 返回的 Checkout URL 也必须是绝对 HTTPS URI。
- Collection Redirect URL 继续使用 `PAYMENT_REDIRECT_ORIGINS` 白名单，生产使用 HTTPS，仅开发允许 loopback HTTP；两种 Callback URL 只能由后端 `callback-base-url` 生成，不能由客户端或 Admin 提交。
- 生产 `callback-base-url` 必须使用 HTTPS，开发允许 loopback HTTP；所有 URI 在进入 Strategy 前完成结构校验，Strategy 不修复或猜测地址。
- Provider HTTP Connect Timeout 使用 `15s`，Response Timeout 使用 `60s`，继续由 `app.payment.connect-timeout/response-timeout` 类型化配置管理，不在 Strategy 内硬编码。
- Collection/Transfer POST 禁止 HTTP Client 或框架自动重试和自动跟随 `3xx`；统一使用 `application/x-www-form-urlencoded; charset=UTF-8`。非 `2xx` Collection 关闭本地交易，非 `2xx` Transfer 在抢占后保持 `TRANSFERRING` 并按 `UNCERTAIN` 处理。
- 超时、连接异常或线程中断不得更换 Payment Transaction Number 重试。

### 领域边界

- Deposit（充值）和 Withdrawal（提现）继续作为独立业务流程存在。
- Payment Channel 是两者共享的 Provider 接入配置，不属于单独的 Deposit 资源。
- Payment Provider 是选择 Payment Channel Strategy 的唯一协议身份。
- Provider Channel Code 是 Payment Channel 和 Payment Bank 共享的通道编码，不是 Strategy 名称。
- Payment Bank 是转账可用的 Provider 银行配置，不等同于 Customer 的 Withdrawal Account。
- Provider Channel Code 单独不能唯一确定 Payment Channel；Collection 使用 Payment Channel ID，Transfer 使用 Payment Bank 与冻结路由事实，Callback 使用本地 Payment Transaction Snapshot。

### 模块边界

- 充值服务负责构造收款所需事实、持久化 Deposit 和处理最终收款结果。
- 提现服务负责构造转账所需事实、维护 Withdrawal 状态和处理最终转账结果。
- Payment Channel Strategy 负责 Provider 字段映射、签名、HTTP 调用、同步响应校验、回调解析、回调验签及 Provider 响应格式。
- Strategy 与充值、提现业务通过专用传输类型或窄业务端口协作，不直接消费业务 BO。

### 数据与上线边界

- 新实现替换旧实现，不保留旧表名、旧 Java/TypeScript 资源名、旧页面目录、旧 API 路由或旧本地化消息键，除非后续访谈明确提出兼容要求。
- Payment Channel 必须始终具有完整、彼此独立的收款和转账地址与密钥；不存在单向或部分配置状态。
- Collection 与 Transfer 的金额范围由各自业务边界负责，Payment Channel 不参与金额上下限控制。
- Payment Transaction 创建时冻结完整 Payment Channel 执行配置（包括对应操作的 Endpoint 与 Secret）；后续 Initiation、Callback 和历史记录不读取当前可变配置。
- 新部署 SQL 直接声明当前最终表结构，不通过先创建旧表再执行重命名来间接得到新结构。
- 增量 SQL 以当前上线结构为起点执行表重命名、字段和约束调整、数据清理及数据重建。
- 增量 SQL 清空旧 Payment Channel；新旧部署 SQL 都只交付空表结构，真实 NekPay 凭据只能由授权 Admin 在部署后写入，不得提交到仓库。
- 生产迁移保留全部 Deposit、Payment Transaction 和 Provider Callback Log 历史记录，不物理清空财务业务历史。
- 旧 Payment Transaction 迁移为 `type=DEPOSIT`、`operation=COLLECTION`、`ref_id=原 deposit_id`，保留 Transaction Number、状态、金额、Checkout/Redirect/Callback、完成信息和日志关联。
- 旧终态/关闭交易缺少 Merchant ID 等新执行事实，其 `payment_channel_id/provider/provider_channel_code/mch_id/endpoint/secret` 允许整组为空且只用于历史查询；不保留旧 Strategy 或执行能力。
- 新 Payment Transaction 必须整组写入完整 Payment Channel Snapshot；数据库约束禁止新 `IN_PROGRESS` 交易缺少执行快照，也禁止部分快照。
- 生产切换使用维护窗口：先禁用旧 Deposit Channel、停止新 Deposit，等待旧订单支付窗口结束，并在 Provider 后台确认没有仍可支付的开放订单。
- 增量迁移前强制要求不存在 `Deposit=PENDING` 或 `PaymentTransaction=IN_PROGRESS`，任何异常状态配对都中止迁移；只保留 `PAID/COMPLETED`、`CANCELLED/CLOSED` 历史。
- 不保留旧 Strategy、Mock 或 Callback 路由；迁移后旧 Provider Callback 返回 `404`。外部核实确已支付的旧交易只能通过 Admin Deposit Completion 人工处理。
- Payment Transaction 多态业务引用及其无外键取舍记录于 [ADR-0025](adr/0025-use-a-polymorphic-payment-transaction-reference.md)。
- 数据库和领域时间继续使用 UTC。实现阶段暂时按 UTC 格式化和解析 NekPay 的 `order_date`、`apply_date`、`applyDate`；不得使用服务器默认时区。
- NekPay 协议实际时区尚未最终确认，必须在真实通道联调测试后复核，并据实补充 Strategy、测试和本文档。

### 真实联调与回归测试补充说明

1. 当前 NekPay 接入资料只包含测试商户及测试配置，尚未通过真实回归证明可直接用于生产。测试 Merchant ID、Endpoint 和 Secret 只能通过本地或部署环境配置注入，不得写入 SQL、源码、本文档、测试快照或普通日志。
2. NekPay `pay_type`，即 `providerChannelCode`，当前首先尝试文档测试商户表中列出的 `520`；如果测试商户不接受或无法完成目标流程，再尝试用户补充的候选值 `523`。每次尝试必须记录请求时间、候选值、脱敏后的同步响应、回调结果和最终结论，不能在同一 Payment Transaction 上切换 Provider Channel Code。
3. 新部署与 Payment Bank 基础数据仍以 `nekpay/520` 作为当前交付基线。若联调 `523`，必须在本地测试配置中同时准备 `providerChannelCode=523` 的 Payment Channel 和对应 Payment Bank 路由，保证 Payment Channel、Payment Bank、Withdrawal Snapshot 与 Payment Transaction Snapshot 使用同一个 Provider Channel Code；不得只修改出站 `pay_type`。
4. 真实回归的 Collection Callback 与 Transfer Callback 使用当前电脑系统的 Nginx 加 Cloudflare Tunnel 暴露本地开发服务。已获得对本机 Nginx 和 `cloudflared` 的安装、启动、停止、配置、重载及 Tunnel 管理授权。实施时必须读取当前后端配置端口，由 Nginx 反向代理到该端口，再将 Tunnel 提供的 HTTPS 公网地址配置为后端生成 Callback URL 的外部基址。
5. Tunnel 回归必须分别验证 Collection Callback 和 Transfer Callback：公网 HTTPS 可达、路径中的 `transactionNo` 正确、本地 Snapshot 能在验签前选择 Strategy、Strategy 能读取并验签实际载荷、本地事务提交后才返回 NekPay ACK。测试完成后停止临时 Tunnel；任何 Tunnel 凭据、Secret、签名和完整银行卡号不得进入仓库或普通日志。
6. 当前未知 NekPay Collection Initiation 返回的 Checkout 页面形态、交互步骤、页面跳转和回调时序。真实联调需要直接发起测试 Collection，记录脱敏后的 `checkoutUrl` 协议事实、浏览器流程、`page_url` 跳转、异步回调先后顺序及最终业务状态；不得根据其他支付平台经验预设 Checkout 行为。
7. 当前未知测试商户可接受的 Transfer 银行与收款账户格式。候选 Bank Code 从 [`二、尼日利亚银行名称编码.xls`](channel/nekpay/二、尼日利亚银行名称编码.xls) 选取，并结合 [`三、收款（代收）对接文档.md`](channel/nekpay/三、收款（代收）对接文档.md) 中的测试商户与 Provider Channel Code 信息安排测试组合。
8. Transfer 联调只使用明确标识为测试数据的合成 `accountHolder` 和 `accountNumber`，不得冒用真实个人身份或真实银行卡数据。账户号码长度、字符集、银行匹配规则以及测试环境是否会真实出款均属于待验证的 Provider 事实；先使用最小测试金额逐组尝试，保存脱敏证据，并在确认测试环境不会造成真实资金损失后继续扩大覆盖。
9. 联调发现的可接受 `providerChannelCode`、Bank Code、账户格式、Checkout 行为、Callback Content Type/字段、实际时区或 ACK 重试行为必须回写 Strategy 测试与本文档。未得到实测证据前，这些内容只属于测试假设，不提升为业务规则。

### 安全边界

- 代收密钥和代付密钥不能混用。
- 密钥不得出现在普通列表响应、日志、异常消息或前端持久状态中。
- 本次不新增字段级加密基础设施；`collection_secret`、`transfer_secret` 和 Payment Transaction Snapshot `secret` 以可逆数据库字符串保存，不能哈希、Base64 伪装或使用硬编码应用密钥。
- Secret 是 Admin API 的只写字段：创建时必须提供；更新时省略或留空表示保持原值，提交非空新值才替换；查询响应永不返回当前值。
- Java 实体字符串化、结构化日志、异常、Provider Callback Log 和 Withdrawal `errorMsg` 必须排除或脱敏 Secret；数据库访问、备份和导出按敏感凭据保护。
- 如后续引入字段级加密，必须另行确认主密钥来源、认证加密格式、密钥版本和生产数据迁移流程。
- Withdrawal `errorMsg` 必须是可供 Admin 安全查看的脱敏消息，不得保存堆栈、密钥、签名或完整 Provider 原始响应。
- 未验签回调不能改变 Deposit、Withdrawal、余额、账本或累计金额。
- 回调 Strategy 在验签前由本地 Payment Transaction Snapshot 的 Provider 选择；Callback Payload 字段不得参与 Strategy 路由。
- Provider 回调必须在本地业务处理成功后才返回成功确认，避免 Provider 停止重试而本地事务未完成。
- 网络超时或无法确认的代付同步结果不能直接视为失败并使用新商户转账单号重试。

## 实施计划

### 第一阶段：完成需求与领域确认

1. 确认提现转账的触发点、持久化生命周期、幂等规则、失败处理和人工对账边界。
2. 确认 Provider Channel Code 与 Bank Code 的 Payment Bank 组合唯一约束。
3. 在决定满足 ADR 条件时记录相应架构决策。

### 第二阶段：数据库与资源术语替换

1. 编写带日期的增量变更 SQL。
2. 直接修改空库部署 SQL 为最终表结构。
3. 重命名 Payment Channel、Payment Bank 的后端资源、API、权限、菜单、前端类型、页面和本地化消息。
4. 清除旧术语、旧表名和旧实现引用。
5. 重新生成 NekPay Payment Bank 基础数据 SQL。

### 第三阶段：Payment Channel Strategy 重构

1. 定义 Payment Provider 及唯一 Strategy Registry。
2. 定义强类型的 Collection Initiation 请求/结果和 Transfer Initiation 请求/结果。
3. 定义 Collection Callback 和 Transfer Callback 的独立边界。
4. 将充值流程迁移到新的 Strategy 契约。
5. 将通用回调分发改为按可信本地 Payment Provider 选择 Strategy，并把原始 Servlet 请求和响应交给 Strategy。
6. 删除 `DepositChannelStrategy`、基于 `supports...` 猜测策略的分发和旧 Mock 通道实现。

### 第四阶段：NekPay 接入

1. 实现代收请求字段映射、签名、表单提交、同步响应验签和支付 URL 解析。
2. 实现 Collection Callback 读取、验签、金额与订单校验、充值幂等完成及 Provider ACK。
3. 实现代付请求字段映射、签名、表单提交和同步受理结果处理。
4. 实现 Transfer Callback 读取、验签、状态映射、提现最终状态处理及 Provider ACK。
5. 对商户号、业务单号、金额、Provider 单号和通道快照进行一致性校验，并将每次 HTTP 投递记录为 Provider Callback Log。
6. NekPay 无时区字段先显式使用 UTC，不读取服务器默认时区。

### 第五阶段：管理端与移动端调整

1. 将充值通道页面替换为支付通道页面，并提供 Payment Provider、Provider Channel Code 与两套操作配置字段。
2. 将提现银行页面替换为支付银行页面。
3. 调整提现操作，使其通过 Payment Channel 发起 Transfer，不再由同步响应直接标记 `PAID`。
4. 调整移动端使用的 Payment Channel 与 Payment Bank API 术语和类型。

### 第六阶段：验证与评审

1. 以已确认的 Strategy 公共接口、Strategy Registry 和 NekPay 协议为测试 seam，逐个执行 red-green TDD。
2. 使用 MySQL 8 Testcontainers 验证表名、非空约束、复合唯一键、Payment Bank Provider Channel Code 非唯一约束、迁移 SQL 和新部署 SQL。
3. 运行后端快速测试及完整 `mvn verify`。
4. 运行 Admin 与 Mobile 的格式化、Lint、类型检查和相关测试。
5. 搜索并确认不存在 `DepositChannel`、`WithdrawalBank`、`nv_deposit_channel`、`nv_withdrawal_bank` 等被替换的旧引用。
6. 按仓库 code-review 流程分别复核规格符合性和编码规范。
7. 使用真实 NekPay 测试交易核对请求与回调时间，确认 Provider 实际时区；若不是 UTC，在上线前同步修正 Strategy 常量、日期测试和本文档。
8. 使用测试商户分别尝试 `providerChannelCode=520`，以及必要时的候选值 `523`；每个测试组合保持 Payment Channel、Payment Bank 和交易快照路由一致，并记录脱敏证据。
9. 从 NekPay 银行编码表选择候选银行，为每个候选生成明确标识为测试数据的账户姓名和账号，以最小测试金额验证 Transfer 请求字段、银行/账号格式、同步受理结果和最终异步结果。
10. 在当前电脑配置 Nginx 与 Cloudflare Tunnel，将两个独立 Callback URL 暴露给 NekPay，并完成 Collection 与 Transfer 的公网回调闭环验证。
11. 通过实际 Collection 观察 Checkout URL、收银台页面、Customer 操作、Redirect 与 Callback 的先后关系；将确认后的协议事实固化为自动化测试和文档。
12. 联调结束后停止临时 Tunnel、清理临时敏感配置，复核仓库与日志中没有 Merchant Secret、签名、Tunnel 凭据或完整测试账号。

## 实施与联调记录（2026-08-18）

### 已完成实施

1. 已完成 Payment Channel、Payment Bank、共享 Payment Transaction、Collection/Transfer Strategy、NekPay 协议适配、双回调分发、Withdrawal Transfer 生命周期、Admin 与 Mobile 术语和操作入口改造。
2. 已提供空库直接部署 SQL 和 `2026-08-18` 增量变更 SQL；增量脚本已在从变更前部署脚本构造的 MySQL 8.4 数据库上验证通过，Payment Bank 基础数据共 445 条。
3. 本地开发数据库在迁移前已复制到 `novum_before_payment_20260818`，随后应用增量变更并装载 Payment Bank 基础数据。迁移按已确认边界清空旧 Payment Channel 和 Withdrawal Account，保留 Withdrawal 业务记录及账户快照。
4. 自动化测试覆盖 NekPay 请求/响应签名、Collection/Transfer Callback、重复与冲突回调、Withdrawal 最终失败释放、Deposit 超时回收不得处理 Transfer、数据库结构与前后端契约。最终源码已通过完整后端 `mvn verify`、Admin/Mobile 类型检查、Admin 财务测试、Mobile 全部 163 项测试以及 Admin/Mobile 生产构建。
5. 交付范围的格式检查、ESLint 和 Oxlint 已通过。仓库级 `pnpm lint` 仍只报告用户提供且未修改的四份 `docs/channel/nekpay/*.md` 原始通道文档不符合 Oxfmt；这些外部资料按原样保留，不在本次实现中重排。

### NekPay 测试环境事实

1. `providerChannelCode=520` 的 Collection Initiation 已被测试商户同步接受并返回 HTTPS Checkout URL，因此本轮没有尝试候选值 `523`。
2. Checkout 页面通过嵌入页面展示约十分钟倒计时、NGN 金额、收款银行账户、转账附言，以及完成银行转账后确认付款的操作。由于继续操作会代表用户执行外部资金行为，本轮未实际转账或点击付款确认，因此 Collection Redirect、Collection Callback 和最终入账时序仍未得到实测证据。
3. NekPay Transfer 对金额 `1.00` 同步返回 `REMIT_AMT_SINGLE_PEN_LIMIT:100-5000`；这表明当前测试商户实际允许的单笔范围至少不是文档所述的 `1-100`。系统按不确定结果保持 `TRANSFERRING + IN_PROGRESS`，没有释放占款或换交易号重试。
4. 使用 `NGR044`、明确标识为测试数据的合成账户和金额 `100.00` 发起 Transfer，NekPay 同步返回受理并提供 Provider Transaction Number。该事实只证明请求字段与合成账户格式通过同步入口，不证明账户真实有效或款项最终到账。
5. Nginx 与 Cloudflare Tunnel 的公网 HTTPS 路由已验证可到达本地两个 Callback 入口。受理后的 Transfer 等待超过十分钟仍未收到 Provider Callback；两笔联调 Withdrawal 均保留 `TRANSFERRING + IN_PROGRESS` 供外部商户后台人工对账，未人为标记成功或失败。
6. 联调结束后已停止临时后端和 Cloudflare Tunnel，删除专用 Nginx 反代并重载系统 Nginx；同时清理合成 Withdrawal Account、临时金额选项和测试支付密码，恢复原提现费率、限额与处理时间窗。测试 Payment Channel 配置只保留在本地开发数据库，不进入仓库。
7. NekPay 接受了按 UTC 生成的 Initiation 时间，但因未收到真实 Callback，Provider Callback 时间字段的实际时区仍不能确认。Strategy 继续显式使用 UTC，此项必须在收到真实回调后复核。

## 尚待逐项确认

以下核心边界会改变生产迁移或业务数据结果，确认前不得进入实现：

当前没有阻塞实现的核心业务边界。

以下内容允许按已注明的临时边界实现，但必须在指定验证点补充确认：

1. NekPay 无时区日期字段当前显式采用 UTC；真实通道联调测试后确认实际 Provider 时区并更新实现、测试和文档。
2. `providerChannelCode=520` 已通过 Collection 同步受理和 Transfer 同步受理；候选值 `523` 本轮不再尝试。最终生产可用值仍须由正式商户配置确认。
3. Collection Checkout 页面形态和主要人工步骤已经观察；实际付款后的 Redirect/Callback 时序仍须在获得明确资金操作授权后补充。
4. `NGR044` 与本轮合成账户格式已通过 Transfer 同步入口，但账户真实性校验、测试环境是否实际出款和最终异步结果尚未确认。

## 访谈状态

- 已完成：Payment Channel 的领域身份、“一条通道同时支持收款和转账”、完整双向配置及旧字段删除边界；Deposit 与 Collection、Withdrawal 与 Transfer 的术语分离；Payment Transaction 是 Collection 与 Transfer 的共享交易载体；Payment Transaction Amount、Payment Transaction ID、Payment Transaction Number 与 Provider Transaction Number 的身份分离；Payment Operation 使用 `COLLECTION | TRANSFER`；Payment Transaction Status 与两种业务状态分离；Collection/Transfer Callback 与共享 Provider Callback Log；Payout 不作为独立领域概念；Payment Provider、Provider Channel Code、Bank Code、Merchant ID、Collection/Transfer Endpoint 与 Secret 的领域和字段命名；Payment Bank 及 Bank Account Identity 的领域身份。
- 已冻结：支付领域规范术语基线。后续代码、数据库、API、SQL 和文档必须采用该基线；只有发现新的领域歧义时才重新打开术语讨论。
- 已确认：Payment Channel 删除 `min_amount/max_amount`，不负责 Collection 或 Transfer 金额上下限；Payment Channel Snapshot 冻结历史交易所需执行配置。
- 已确认：Withdrawal 新增 `TRANSFERRING`、`TRANSFER_FAILED` 和 Admin-only `errorMsg`；审核拒绝、转账成功、转账失败/拒绝分别收敛到 `REJECTED`、`PAID`、`TRANSFER_FAILED`。
- 已确认：Withdrawal 审核通过与 Transfer Initiation 分离；只有 Admin 对 `APPROVED` Withdrawal 执行“发起打款”才调用 Provider。
- 已确认：`PENDING/APPROVED` 可以人工驳回；`TRANSFERRING` 禁止直接驳回，只有最终回调或确认外部对账结果才能进入 `PAID/TRANSFER_FAILED`。
- 已确认：`REJECTED/TRANSFER_FAILED` 一次性释放完整 Withdrawal Hold 并追加账本，终态 Withdrawal 不得再次发起 Transfer。
- 已确认：每笔 Withdrawal 最多一笔 Payment Transaction；首次发起的完整本地校验在创建交易前完成，已存在交易时必须复用原 Transaction Number，Provider 可能收到请求后禁止新建或换号重试。
- 已确认：Payment Transaction Status 使用 `IN_PROGRESS/COMPLETED/FAILED/CLOSED`，Transfer 与 Withdrawal 的四组合法状态配对已固定。
- 已确认：旧单笔/批量标记已支付入口删除；仅 `TRANSFERRING` 支持带原因和操作者审计的单笔成功/失败人工对账。
- 已确认：Payment Bank 使用 `(provider, provider_channel_code, bank_code)` 复合唯一键，两个 Code 单列均不唯一。
- 已确认：Payment Bank 路由身份不可变、运行时只禁用不删除；禁用阻止新绑定和新 Withdrawal，但不影响任何已提交 Withdrawal。
- 已确认：Payment Channel 路由身份不可变、运行时只禁用不删除；禁用阻止新交易，配置修改不影响已发起操作及其快照。
- 已确认：Payment Transaction 使用 `type + refId + operation` 多态引用，唯一键为 `(type, ref_id)`，不使用 `deposit_id/withdrawal_id` 或 `opt`。
- 已确认：`APPROVED -> TRANSFERRING` 是 Provider 调用权的原子抢占，外部 HTTP 在事务提交后执行，异步回调和同步响应不得互相覆盖终态。
- 已确认：`TRANSFER_FAILED` 不得进入 `PAID`；两个终态矛盾的迟到 Provider 通知必须人工处理。
- 已确认：Payment Transaction Snapshot 只复制当前 Payment Operation 的配置，字段直接使用 `endpoint/secret`，不存在 Operation Endpoint/Secret 术语。
- 已确认：本次不新增字段级加密；Secret 可逆存储但只写、不回显，并从日志、异常、回调记录和实体字符串化中严格排除。
- 已确认：Callback Payload 当前只支持 Query/Form/JSON/文本，日志上限 64 KiB；二进制与文件流处理、Base64、哈希元数据均不在本次范围。
- 已确认：Provider Callback Log 只记录能够关联真实 Payment Transaction 的请求；未知交易和路由不匹配不落业务日志表。
- 已确认：NekPay Callback 仅对已应用或终态一致的重复通知返回 `200 success`；协议校验失败、未知交易和内部异常分别返回 `400/404/500 failure`。
- 已确认：相互矛盾的成功/失败终态回调记录 `OUTCOME_CONFLICT`、告警并返回 `409 failure`，禁止自动切换终态。
- 已确认：业务 `CallbackProcessingResult` 与日志 `ProviderCallbackLogResult` 分离，并使用已固定的三值、五值枚举。
- 已确认：`TransferInitiationResult` 使用 `ACCEPTED/UNCERTAIN`，同步结果不表达最终 Transfer 成功或失败。
- 已确认：`CollectionInitiationResult` 只表达已校验创建成功；失败或不确定关闭本地交易，但仍接受迟到的成功回调。
- 已确认：Initiation Config、Request、Result、TransferRecipient 的字段和 Java 类型，以及 Strategy 与业务服务的编排伪代码已固定。
- 已确认：Collection/Transfer Callback Context 使用 Config 加五项本地预期事实，Provider Transaction Number 可由第一次有效回调补充。
- 已确认：Collection/Transfer Callback DTO 使用最小业务字段；Outcome 分别为单值 `SUCCEEDED` 和双值 `SUCCEEDED/FAILED`。
- 已确认：所有回调原始金额、实收金额或转账金额都必须与 Payment Transaction Amount 数值相等，不支持部分或超额处理。
- 已确认：Payment Transaction `initiatedAt` 创建时截断到整秒，NekPay 同步响应与回调时间必须解析为同一 Instant。
- 已确认：Payment Channel Endpoint、Checkout URL、Redirect URL 和 Callback URL 的 HTTPS、白名单、后端生成及结构校验边界已固定。
- 已确认：Provider HTTP Connect/Response Timeout 为 `15s/60s`，POST 不自动重试或跟随 Redirect，Transfer I/O 异常保持结果不确定。
- 已确认：当前 Payment Bank 基础数据统一归属 `provider=nekpay`、`providerChannelCode=520`；未来多通道时每个 Provider Channel Code 各有一套银行记录。
- 已确认：生产增量迁移物理清空全部 Withdrawal Account，不保留或映射旧账户，Customer 必须重新绑定。
- 已确认：Withdrawal 不保存 Payment Bank ID 或持久 Withdrawal Account 引用；保留完整 Provider、Channel、Bank、Account 快照，存量行补充 `nekpay/520`。
- 已确认：增量迁移清空旧 Payment Channel，新部署不初始化 Mock 或真实凭据；授权 Admin 上线后创建真实 `nekpay/520` 通道。
- 已确认：保留旧 Deposit、Payment Transaction 和 Callback Log 历史；旧终态交易允许执行快照整组为空，新交易必须完整。
- 已确认：生产使用维护窗口保证无 `PENDING/IN_PROGRESS` 旧收款，不保留旧 Strategy/Callback；迟到付款只能人工完成。
- 已确认：Collection/Transfer Description 分别确定性生成 `Deposit {transactionNo}`、`Withdrawal {transactionNo}`，不使用客户或 Admin 输入。
- 核心业务需求与边界确认完成；Provider Channel Code、Checkout、Transfer 银行/账户格式、Callback 实际载荷与时区等外部协议事实仍需通过真实联调收敛，但不阻塞按当前接口边界实施。
- 当前阶段：数据库、后端、Admin、Mobile、自动化测试和最终评审完成；只等待 NekPay 外部对账结果。
- 临时确认：NekPay 无时区字段先按 UTC 实现；真实通道联调测试后必须复核并补充实际时区。
- 联调补充：当前只有 NekPay 测试商户资料；`520` 是交付基线与首选测试值，`523` 是必要时尝试的候选值，不是已确认的固定 Provider 事实。
- 联调授权：真实回归允许在当前电脑安装、配置、启动、停止和重载 Nginx 与 Cloudflare Tunnel，用于把本地 Collection/Transfer Callback 暴露到公网。
- 联调待查：Checkout 实际体验、可用提现银行、合成账户格式和测试环境出款性质由实现后的真实测试发现并回写。
- 已完成：提现 Transfer 生命周期、并发、回调、失败释放和人工对账核心边界。
- 已完成：Payment Bank 基础数据、存量引用、Payment Channel 和旧交易生产迁移实现及 MySQL 8.4 脚本验证。
