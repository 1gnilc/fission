# Mobile Application

[English](CONTEXT.md)

Mobile Application 独立于管理系统为 Customer 提供服务。

## 身份

**Customer（客户）**：可以使用 Mobile Application 的个人身份。它与 Admin User 不同，不继承管理员角色、导航或会话契约。_避免使用_：Mobile User、Admin User、End User、App User

**Customer Session（客户会话）**：Customer 经过认证的登录状态。它独立于 Admin Session，可以在不改变 Customer 身份的情况下刷新或撤销。

**Customer Online Presence（客户在线状态）**：Customer 级 Redis 标记，表示任意 Customer Session 在过去 15 分钟内调用过 `GET /customer/user-info`。每次调用都会续期共享生命周期；一个会话退出不会移除该标记，且只有此前不存在在线状态时才会更改活跃 IP 字段。

**Allowed Weekdays（允许星期集合）**：由 Admin 选择、表示某个每周业务日程在其配置 Time Zone 的哪些星期允许操作的集合。它是任意集合，不是“开始星期到结束星期”的区间；Withdrawal 提交与 Complete Work 分别使用独立的 Allowed Weekdays 配置。_避免使用_：Weekday Range、Start Weekday、End Weekday、星期范围

**Customer Access Baseline Role（客户访问基线角色）**：每个有效 Customer 都必须保留的内置 `customer` 角色。_避免使用_：Customer Admin Role、Mobile User Role

**Country Calling Code（国际区号）**：限定 Customer 本地手机号的国际电话前缀。Customer 注册和登录当前只支持 `+1` 和 `+234`；界面语言与该值相互独立。_避免使用_：Area Code、Registration Market、Language Code

**Customer Phone Identity（客户手机号身份）**：`dialCode` 与本地 `phone` 的唯一组合，用于注册和登录。`phone` 只包含本地号码数字，并按提交原值校验和存储；Customer 没有单独的用户名或拼接后的完整手机号值。_避免使用_：Username、Full Phone String

**Phone Validation（手机号校验）**：后端按原值校验 `dialCode` 与 `phone` 是否只包含允许的数字并满足长度限制，不做 trim，也不推断国家号码规划。Mobile 将选择范围限制在受支持区号内，但不拥有最终有效性决策。

**Customer Password Rule（客户密码规则）**：Customer 密码长度为 8-64 个字符，必须至少包含大写字母、小写字母、数字和特殊字符这四类中的三类，并且不能包含空白。密码使用 BCrypt 存储，同一规则适用于注册和每次密码修改。Customer 自助服务只支持经过认证的“当前密码改为新密码”；成功后保留现有 Customer Session，且不存在忘记密码找回流程。

**Customer Payment Password（客户支付密码）**：由 Customer 持有、被所有受保护财务操作共用的一个可空六位 ASCII 凭据。首次设置只需要新值，之后修改需要当前值；全部验证场景累计连续失败五次会锁定 30 分钟，验证成功或 Admin 重置会清除共享失败和锁定状态。Admin 重置只把它恢复为未设置状态，绝不选择替代值。_避免使用_：Withdrawal Account Payment Password、Withdrawal PIN

**Customer Profile（客户资料）**：由 Customer 维护的 `nickname`、`avatar` 和可选 `email`。它不包括 Customer Phone Identity、Invitation Code、Referral Relationship、Referral Tier、Customer Account Status、财务值或登录密码。

**Customer Account Status（客户账户状态）**：Customer 的启用或禁用访问状态。禁用状态会撤销 Customer Session，并阻止登录、刷新和 Customer 主动操作，但不会删除身份、取消已有财务记录、移除 Referral Relationship、抑制被动 Referral Reward、暂停 Qualified Direct Referral 计数或暂停自动 Referral Tier Progression。重新启用后必须重新登录。财务限制属于不同关注点。_避免使用_：Reward Status、Financial Freeze

## 编辑内容

**About Us Content（关于我们内容）**：由 Admin 维护并展示在 `/my/about-us` 的可缺省单例多语言富文本正文；页面与导航标题仍是该资源之外的 Mobile 界面文案。首次保存前，Mobile 保留路由并展示本地化空状态，不回退至打包内容；首次保存后，Admin 原地更新它，不提供创建、删除、启用、禁用或版本化生命周期。_避免使用_：About Us Setting、About Us Publication、关于我们设置、关于我们发布物

**Editorial Content Locale（编辑内容语言区域）**：Admin 编写业务内容时可用的三个语言区域之一：`en-US`、`ha-NG` 或 `yo-NG`。

**Content Variant（内容语言版本）**：一个编辑内容资源针对某一 Editorial Content Locale 编写的版本。英文版本必填；Hausa 与 Yoruba 版本可选，缺失时回退至英文。

**Announcement Scope（适用范围）**：Announcement 对用户的适用规则：`ALL_CUSTOMERS` 或 `SPECIFIC_CUSTOMERS`。它只能在 Announcement 禁用时切换；选择全部用户会清空显式接收者，选择指定用户则要求接收者集合非空。_避免使用_：Announcement Audience、公告受众、User Type、Announcement Type、用户类型、公告类型

**Announcement Enablement（公告启用状态）**：人工控制 Announcement 是否具备展示资格的状态；任一 Scope 均可同时启用任意数量的 Announcement，公告没有定时开始或失效时间。

**All-Customer Announcement（全体 Customer 公告）**：面向全部 Customer 的 Announcement，可以同时启用多条。

**Targeted Announcement（指定 Customer 公告）**：面向一个由 1 至 1000 名 Customer 组成、明确且可立即变更的集合的 Announcement，可以同时启用多条且接收者集合可以重叠；Customer 命中的每条公告都各自适用。_避免使用_：User Announcement、Personal Announcement、用户公告、个人公告

**Announcement Recipient（公告接收者）**：被明确纳入某个 Targeted Announcement 的 Customer。接收者关系与 Customer Account Status 相互独立；禁用 Customer 会保留关系，但在该 Customer 重新启用并登录前不能访问公告。

**Announcement Publication Time（公告发布时间）**：Announcement 最近一次从禁用切换为启用时记录的 UTC 时间点，用于决定展示顺序；禁用后仍然保留，只有首次已知发布前为 `null`。重新启用会刷新该时间，正文编辑不会。_避免使用_：Announcement Create Time、Announcement Update Time、公告创建时间、公告更新时间

**Applicable Announcement（适用公告）**：适用于一次 Mobile 访问的已启用 Announcement。已认证 Customer 获得自己作为接收者的全部 Targeted Announcement 以及全部 All-Customer Announcement；匿名访问只获得 All-Customer Announcement，Server 解析时绝不接受 Mobile 传入的 Customer 标识。_避免使用_：Current Announcement、当前公告

**Announcement Presentation Queue（公告展示队列）**：Server 一次加载按权威顺序返回全部 Applicable Announcement 后形成、由 Mobile 每次展示一条的固定有序集合。Targeted Announcement 排在 All-Customer Announcement 之前；同一 Scope 内，Announcement Publication Time 较晚的排在较早的前面，时间相同时由较大的 Announcement ID 优先。确认第一条后在本地继续下一条直到队列耗尽；Server 后续变更只影响下一次加载。

**Announcement Acknowledgement（公告确认）**：确认或关闭 Announcement 时产生的同一个 Customer 侧结果，以 Announcement ID 标识并且只在当前 Mobile 应用运行期内存在；两个控件不会产生不同的业务状态，该结果不是持久化或按身份隔离的回执。_避免使用_：Announcement Read Receipt、Announcement Close Result、Announcement Confirm Result、公告已读回执、公告关闭结果

## 财务

**Platform Currency（平台货币）**：所有 Customer 余额和财务记录使用的唯一货币。当前每个 Customer 的 Platform Currency 都是尼日利亚奈拉（`NGN`），与 Country Calling Code 无关。

**Financial Amount Rule（财务金额规则）**：每个 Platform Currency 金额都恰好保留两位小数，计算值使用 `HALF_UP` 舍入。财务金额是定点数值，不是二进制浮点数。

**Deposit（充值）**：Customer 请求增加资金的业务记录，包括待处理、已支付或已取消生命周期。Deposit 由成功的 Collection 提供资金。中文产品标签保持为“充值”。_避免使用_：Recharge、Top Up、Collection

**Collection（收款）**：通过 Payment Channel 为 Deposit 接收外部资金、并由 Payment Transaction 承载的面向 Provider 操作。它与 Deposit 业务记录不同。_避免使用_：Deposit、Provider Payment、Pay-in、代收

**Collection Initiation（发起收款）**：向 Provider 提交一笔新 Collection 请求。它不表示已经收到外部资金。_避免使用_：Collect、Pay、Create Payment

**Collection Initiation Result（收款发起结果）**：包含 Checkout URL 和 Provider Transaction Number 的同步已校验创建结果。只有 Provider 确认 Collection 订单创建成功时才存在；发起失败或结果不确定会关闭本地交易，但迟到的验签成功回调仍可完成它。_避免使用_：Collection Status、Collection Success、Payment Result、收款成功

**Collection Description（收款说明）**：由 Deposit 边界确定性生成的 `Deposit {transactionNo}` Provider 值。NekPay 将其作为必填 `goods_name` 传输，但这不表示 Deposit 是商品。_避免使用_：Goods Name、Product Name、Subject、Customer Input、商品名称

**Collection Amount（收款金额）**：Collection Initiation 向 Customer 请求的金额。它等于 Deposit Principal，不包含 Deposit Gift 或 Deposit Credit。

**Collected Amount（已收金额）**：Collection Callback 报告 Provider 实际收到的金额。它与最初请求的 Collection Amount 不同。_避免使用_：Actual Amount、Paid Amount、实际金额、支付金额

**Collection Outcome（收款结果）**：Provider 报告的 Collection 业务结果。当前 NekPay 和 WatchPay Callback 只支持 `SUCCEEDED`，不预先声明未出现的失败值。它与 Novum 的 Callback Processing Result 和 Payment Transaction Status 不同。

**Checkout URL（收银台 URL）**：Collection Initiation 返回、由 Customer 打开以完成付款的 Provider 地址。它与 Collection Redirect URL 不同。_避免使用_：Pay URL、Payment URL、Redirect URL、支付链接

**Payment Channel（支付通道）**：一个可以启用或禁用、同时通过彼此独立的操作凭据和端点支持收款与转账的 Payment Provider 商户接入配置。它由不可变的 Payment Provider 和 Provider Channel Code 共同标识；运行时记录只禁用、不删除。可修改的商户凭据、端点和标题只影响新建 Payment Transaction，已发起操作继续使用不可变 Payment Channel Snapshot。_避免使用_：Deposit Channel、充值通道

**Payment Channel Title（支付通道标题）**：Payment Channel 唯一的人类可读名称，由 Customer 和 Admin 视图共同使用。Payment Channel 不再具有单独的内部名称。_避免使用_：Display Name、Internal Name、Channel Name、通道名称

**Payment Provider（支付提供方）**：用于选择已部署 Payment Channel Strategy 并限定 Provider Channel Code 的稳定协议身份。当前支持值为 `nekpay` 和 `watchpay`，分别展示为 NekPay 和 WatchPay。_避免使用_：Payment Channel Type、Channel Type、支付通道类型、Provider Display Name

**Provider Channel Code（提供方通道编码）**：由 Payment Provider 分配给 Payment Channel 的编码；对于当前 MCH-MD5 Provider，它对应 `pay_type`。它与 Payment Provider 共同标识 Payment Channel，且不属于 Payment Bank。_避免使用_：Provider Code、Payment Channel Code、Channel Code、支付通道编码

**Bank Code（银行编码）**：从 Payment Bank 选择、复制进 Withdrawal Transfer Recipient，并在 Transfer 时从该不可变收款人快照提交的银行路由编码。它与 Provider Channel Code 不同；当前模型不为同一家银行按不同 Payment Provider 映射不同编码。

**Bank Name（银行名称）**：Payment Bank 的人类可读银行名称。进入 Payment Transaction 或 Withdrawal 快照时使用限定字段 `bankName`，以区别其他名称。

**Merchant ID（商户号）**：Provider 分配、由 Payment Channel 的 Collection 和 Transfer 操作共享的商户身份。对于 NekPay，它以 `mch_id` 传输。_避免使用_：Merchant Account、Merchant Code、商户编码

**Collection Endpoint（收款地址）**：Payment Channel 提交 Collection 请求的 Provider API 地址。_避免使用_：Collection Gateway、Deposit Gateway、充值网关

**Collection Secret（收款密钥）**：仅用于签名和验证 Collection 协议消息的 Payment Channel 凭据。_避免使用_：Collection Key、Deposit Secret、充值密钥

**Transfer Endpoint（转账地址）**：Payment Channel 提交 Transfer 请求的 Provider API 地址。_避免使用_：Transfer Gateway、Payout Gateway、代付网关

**Transfer Secret（转账密钥）**：仅用于签名和验证 Transfer 协议消息的 Payment Channel 凭据。_避免使用_：Transfer Key、Payout Secret、代付密钥

**Payment Channel Snapshot（支付通道快照）**：创建 Payment Transaction 时复制的不可变 Payment Channel 展示与执行配置。其 `endpoint`、`secret` 只保存 Payment Operation 选中的值：Collection 复制收款配置，Transfer 复制转账配置。Collection、Transfer、各自的回调和历史记录使用该快照，而不是通道后续状态。_避免使用_：Deposit Channel Snapshot、Operation Endpoint、Operation Secret、充值通道快照

**Deposit Amount Option（充值金额选项）**：Customer 发起 Deposit 时必须选择的预定义金额，包含关联的赠送金额。所选金额和赠送金额会被快照到 Deposit 中，不随后续选项管理改变。

**Deposit Principal（充值本金）**：Customer 通过 Payment Channel 成功支付的金额。它是 Referral Level Reward 和 Referral Tier Reward 的计算基数，不包含任何 Deposit Gift。

**Deposit Credit（充值入账金额）**：已支付 Deposit 增加到 Customer 余额中的总金额，由 Deposit Principal 加上任何适用的 Deposit Gift 组成。

**Customer Deposit Total（客户充值总额）**：Customer 已支付 Deposit 的累计 Deposit Principal，存储为 `depositTotal`。它不包括 Deposit Gift、Registration Gift、Referral Reward 和其他任何余额变动；只要已完成 Deposit 保持最终状态，该值就不会减少。

**Registration Gift（注册赠送）**：从已配置 Setting 一次性计入新注册 Customer 的收入。它以独立账本类型记录，并且只有注册事务提交时才存在。

**Payment Transaction（支付交易）**：通过 Payment Channel 为 Deposit 承载 Collection 或为 Withdrawal 承载 Transfer 的共享面向 Provider 交易。每笔 Deposit 最多具有一笔 `COLLECTION` Payment Transaction，每笔 Withdrawal 最多具有一笔 `TRANSFER` Payment Transaction；不另建 Transfer Attempt。它与两种业务记录都不同。_避免使用_：Deposit Transaction、Withdrawal Transaction、Recharge Transaction、Transfer Attempt

**Payment Transaction Amount（支付交易金额）**：Payment Transaction 使用 `amount` 保存、由 Payment Operation 决定含义的金额。`COLLECTION` 时它是 Collection Amount 的快照；`TRANSFER` 时它是 Transfer Amount 的快照。_避免使用_：Trade Amount、Provider Amount、交易金额、提供方金额

**Payment Transaction ID（支付交易 ID）**：Payment Transaction 的数据库身份。它与通过 Provider 协议传输的 Payment Transaction Number 不同。

**Payment Transaction Number（支付交易号）**：Novum 为 Payment Transaction 生成的全局唯一、不可变商户交易引用。Collection 将其作为 NekPay `mch_order_no` 发送，Transfer 将其作为 `mch_transferId` 发送。重复发起始终复用该值：Novum 保证本地幂等，Provider 拒绝重复交易号作为第二道防线；交易号重复响应不是 Provider 最终业务结果。_避免使用_：Transaction ID、Txn ID、交易 ID

**Payment Transaction Type（支付交易业务类型）**：Payment Transaction 所属业务资源的分类：`DEPOSIT` 或 `WITHDRAWAL`。它与 Reference ID 共同标识所属业务记录，并且与 Payment Operation 不同。_避免使用_：Payment Operation、Provider Type、支付操作

**Payment Transaction Reference（支付交易业务引用）**：Payment Transaction Type 与 `refId` 组成的多态引用，用于标识一笔 Deposit 或 Withdrawal。该组合唯一，因此一笔业务记录最多具有一笔 Payment Transaction。_避免使用_：Deposit ID 独立列、Withdrawal ID 独立列

**Provider Transaction Number（提供方交易号）**：Provider 为 Payment Transaction 分配的交易引用。NekPay 的 Collection 使用 `orderNo`，Transfer 使用 `tradeNo`。_避免使用_：Payment Transaction Number、支付交易号

**Initiated At（发起时间）**：创建时截断到整秒的 UTC Instant，表示 Novum 向 Provider 发起 Payment Transaction 的明确时刻。NekPay 的 Collection 将其格式化为 `order_date`，Transfer 格式化为 `apply_date`；Provider 回显值必须解析为同一个 Instant。_避免使用_：Order Date、Apply Date、Requested At、下单时间、申请时间

**Payment Operation（支付操作）**：Payment Transaction 承载的 Provider 操作：`COLLECTION` 为 Deposit 接收资金，`TRANSFER` 为 Withdrawal 发送资金。它与 Payment Provider 和 Payment Transaction Type 不同。_避免使用_：Business Type、Provider Type、业务类型

**Payment Transaction Status（支付交易状态）**：共享的 Provider 交易生命周期状态：`IN_PROGRESS` 表示尚无最终 Provider 结果，`COMPLETED` 表示最终成功已在本地应用，`FAILED` 表示已明确失败或拒绝，Collection 专用的 `CLOSED` 表示禁止本地继续但仍接受迟到的成功回调。它独立于 Deposit Status 和 Withdrawal Status；业务状态决定 `IN_PROGRESS` Transfer 是否仍可发出。_避免使用_：Pending、Processing、Succeeded

**Collection Redirect URL（收款重定向 URL）**：Checkout 后 Provider 将 Customer 浏览器重定向到的 Mobile 目的地。Mobile 在 Deposit 请求中提供该值，并受后端配置的 Mobile Origin 边界限制。_避免使用_：Payment Redirect URL、Return URL、Callback URL

**Collection Callback（收款回调，异步）**：Provider 报告 Collection 结果的异步通知。它与 Transfer Callback 独立处理。_避免使用_：Payment Callback、Deposit Callback、代收回调

**Collection Callback URL（收款回调 URL）**：由后端生成、供 Provider 发送 Collection Callback 的端点。它与 Customer 浏览器的 Collection Redirect URL 不同。_避免使用_：Payment Callback URL、Return URL

**Transfer Callback（转账回调，异步）**：Provider 报告 Transfer 结果的异步通知。它与 Collection Callback 独立处理。_避免使用_：Payment Callback、Withdrawal Callback、代付回调、打款回调

**Transfer Callback URL（转账回调 URL）**：由后端生成、供 Provider 发送 Transfer Callback 的端点。_避免使用_：Payment Callback URL、Return URL

**Callback Processing Result（回调处理结果）**：Strategy 已经解析和验签 Collection Callback 或 Transfer Callback 后，业务 Processor 返回的 `APPLIED`、`DUPLICATE` 或 `OUTCOME_CONFLICT`。验签失败属于 Provider Callback Log Result，不属于 Processor Result。本地处理失败不产生 Callback Processing Result；Strategy 将该次投递记录为 `PROCESSING_FAILED` 并尝试写出 Provider 失败确认，应用异常不逃逸到 Router。它不描述 Provider 交易结果。_避免使用_：Payment Callback Result、Callback Outcome、Verification Result、回调状态

**Callback Acknowledgement（回调确认）**：Novum 处理 Collection Callback 或 Transfer Callback 后写出的 Provider 协议 HTTP 响应。它不持久化，并且与 Callback Processing Result 不同；NekPay 将小写纯文本 `success` 识别为成功确认。_避免使用_：Callback Response、Ack Result、回调响应结果

**Withdrawal（提现）**：Customer 通过 Withdrawal Account 请求从余额中移出资金的业务记录，包括审核和最终生命周期。Withdrawal 由成功的 Transfer 履行。中文产品标签保持为“提现”。_避免使用_：Cash Out、Transfer

**Withdrawal Transferring（提现转账处理中）**：发起 Transfer 后、最终成功回调完成 Withdrawal 前所处的 `TRANSFERRING` Withdrawal Status。Provider 受理发起请求不等于付款完成。_避免使用_：Processing、Paid、Transfer Success、已支付

**Withdrawal Transfer Failed（提现转账失败）**：Provider 明确报告或人工对账明确判定 Transfer 失败或被拒绝时使用的最终 `TRANSFER_FAILED` Withdrawal Status。它会释放 Withdrawal Hold，之后不能再进入 `PAID`；矛盾的迟到 Provider 通知必须作为人工资金异常处理。它与 Admin 审核拒绝以及结果不确定的发起响应不同。_避免使用_：Error、Exception、Rejected、异常状态

**Transfer（转账）**：通过 Payment Channel 将 Withdrawal 资金发送至其银行账户、并由 Payment Operation 为 `TRANSFER` 的 Payment Transaction 承载的面向 Provider 操作。它与 Withdrawal 业务记录不同。_避免使用_：Withdrawal、Provider Payment、Pay-out、代付

**Transfer Initiation（发起转账）**：向 Provider 提交一笔新 Transfer 请求。它不表示资金已经到达银行账户。_避免使用_：Payout、Pay、Mark Paid、打款成功

**Transfer Initiation Result（转账发起结果）**：Payment Channel Strategy 返回的非空、已验证同步受理结果，包含 Provider Transaction Number。只有 Provider 响应能够建立 Transfer Initiation 成功时才存在；所有非成功均通过异常表达，Result 不包含失败或不确定状态。它不是最终 Transfer Outcome。_避免使用_：Transfer Initiation Status、Transfer Status、Transfer Success、Transfer Failure、转账成功、转账失败

**Transfer Description（转账说明）**：由 Withdrawal 边界确定性生成的 `Withdrawal {transactionNo}` Provider 值。NekPay 将其作为参与签名的 `remark` 传输；它与内部 Withdrawal Remark 不同。_避免使用_：Admin Remark、Withdrawal Remark、Customer Input、提现备注

**Transfer Amount（转账金额）**：发送给 Transfer Recipient 的金额。它等于 Withdrawal Net Amount，不包含 Withdrawal Fee，也不等于原始 Withdrawal 申请金额。

**Transfer Outcome（转账结果）**：Provider 报告的 Transfer 业务结果：`SUCCEEDED` 或 `FAILED`。Provider 的失败和拒绝都映射为 `FAILED`。它与 Novum 的 Callback Processing Result 和 Payment Transaction Status 不同。

**Withdrawal Transfer Recipient（提现打款收款方）**：由单笔 Withdrawal 自有并用于当前或下一次 Transfer Attempt 的银行账户目的地和路由事实，包括 Bank Code、Bank Name、Account Holder 和 Account Number。Admin 仅可在没有活动 Attempt 且 Withdrawal 为 `PENDING`、`APPROVED` 或 `TRANSFER_RETRY_PENDING` 时替换；每次实际提交的事实由对应 Payment Transaction Request Data 保留。修改它不会更新 Customer 保存的 Withdrawal Account；Payment Provider 和 Provider Channel Code 属于 Payment Channel Snapshot。_避免使用_：Transfer Beneficiary、Receiver、Withdrawal Account、提现账户

**Withdrawal Account（提现账户）**：Customer 可选保存的持卡人、银行和账号组合，用于提交 Withdrawal。不存在时，Customer 验证共用的 Customer Payment Password 后只能首次绑定一次，之后不能自行替换；Admin 管理可以在不存在时创建或原地替换，使用 Admin 授权且不需要 Customer 密码。账户不能删除或解绑。_避免使用_：Customer Withdrawal Account List、多个提现账户、Customer 修改提现账户

**Bank Account Identity（银行账户身份）**：Payment Bank ID 与国家无关 Account Number 的组合，在 Withdrawal Account 中全局唯一。相同 Account Number 位于不同 Payment Bank 路由下时形成不同身份；Admin 更新 Withdrawal Account 会释放旧身份并占用替代身份。_避免使用_：单独使用 Account Number、Bank Code 与 Account Number

**Withdrawal Recipient Change Log（提现收款人变更日志）**：Admin 替换单笔 Withdrawal 的 Withdrawal Transfer Recipient 时形成的仅追加日志。它保留必填修改原因、Admin 身份、UTC 操作时间、目标 Withdrawal，以及完整修改前值和修改后值。绑定或后台管理保存的 Withdrawal Account 不创建该日志。_避免使用_：Withdrawal Account Change Log、提现账户变更日志、Withdrawal Bank Information Change、提现银行信息变更、银行编辑历史

**Payment Bank（支付银行）**：独立于 Payment Channel、由 Payment Bank ID 和 Bank Code 标识的可启用或禁用银行配置。其 Channel Tag 可以推荐 Payment Channel，但绝不限制 Admin 选择；禁用会阻止新账户绑定和新 Withdrawal，但不影响已经保存银行快照的 Withdrawal。_避免使用_：Withdrawal Bank、Payment Channel Bank、Bank Institution、提现银行

**Withdrawal Amount Option（提现金额选项）**：Customer 提交 Withdrawal 时可以选择的预定义金额。Customer 不能输入任意金额，每个选项都必须保持在配置的 Withdrawal 范围内。

**Withdrawal Fee（提现手续费）**：根据申请 Withdrawal 金额按百分比计算的费用。计算出的费用金额和最终净支付金额在提交时固定到 Withdrawal 中。

**Withdrawal Submission Time Zone（提现申请时区）**：Admin 配置、用于计算 Withdrawal Submission Window、默认为 `Africa/Lagos` 的 IANA Time Zone ID。它独立于 Work Schedule Time Zone，且绝不由 Customer 或 Customer Session 提供。_避免使用_：Customer Time Zone、Browser Time Zone、Server Time Zone、客户当地时区

**Withdrawal Submission Window（提现申请窗口）**：决定 Customer 何时可以提交 Withdrawal、并按 Withdrawal Submission Time Zone 计算的可选每周日程。同一组 Allowed Weekdays 和每日时间范围同时驱动后端校验与 Mobile 展示；清空日程会移除限制。_避免使用_：Withdrawal Processing Window、Withdrawal Time Limit、提现处理时间窗口

**Withdrawal Hold（提现占款）**：创建待处理 Withdrawal 时从可用余额中移除的完整申请金额。非最终 Withdrawal 代表被占用的资金；批准和 Transfer 不会再次扣除。

**Withdrawal Release（提现释放）**：Withdrawal 到达 `REJECTED` 或 `TRANSFER_FAILED` 时，一次性恢复完整 Withdrawal Hold。它在同一事务中恢复可用余额并追加 `WITHDRAWAL_RELEASE` 账本条目，不增加 Customer Withdrawal Total。_避免使用_：Withdrawal Refund、Transfer Refund、提现退款

**Customer Withdrawal（客户提现）**：持久化的 Withdrawal 请求。Admin 可以从 `PENDING` 或 `APPROVED` 人工驳回，但不能从 `TRANSFERRING` 直接驳回。Transfer 开始后只能终止于 `PAID` 或 `TRANSFER_FAILED`；只有外部对账明确确认失败或拒绝后，Admin 才能人工确认后一个状态。`REJECTED`、`PAID`、`TRANSFER_FAILED` 都是最终状态，每笔 Withdrawal 必须最终到达其中之一。终态 Withdrawal 不能再次发起 Transfer；Customer 无法取消它，并且只能在占款释放后创建新的 Withdrawal。

**Withdrawal Completion（提现完成）**：由已验签且成功的 Transfer Callback 触发、完成 Payment Transaction 并将对应 Withdrawal 标记为已支付的一次性业务转换。重复完成不能再次应用其效果。_避免使用_：Mark Paid、Payout Completion、标记已支付

## Market

**Earning Product（收益产品）**：Market 中可购买的产品，具有 Product Category、Product Level、周期、本金金额、Daily Earning Rate、Managed Image 和启用或禁用状态。代码和页面标识使用 `product`。_避免使用_：设备、设备计划、投资产品

**Product Category（产品分类）**：拥有并组织 Earning Product 的分类。其全局唯一业务标识是 Product Category Code；Earning Product 自身没有独立编码。_避免使用_：Product Type、Category Type

**Product Level（产品等级）**：Earning Product 在一个 Product Category 中的整数等级。它不同于 Referral Level。_避免使用_：VIP Level、Device Level

**Daily Earning Rate（每日收益率）**：从订单本金计算一个 Work Date 收益的百分比。计算结果遵循 Financial Amount Rule，最低为 `0.01` NGN。

**Customer Daily Earning Rate Override（客户每日收益率覆盖值）**：由 Admin 管理、范围为 `0.01%` 至 `100.00%` 且最多两位小数、每次 Complete Work 产生收益时解析的 Customer 层级可选 Daily Earning Rate；存在时替代该 Customer 所有 Earning Product（包括已有订单）的收益率，但不改变已经生成的收益。获授权 Admin 可设置、替换或清空；只有 `null` 表示未设置，此时各 Earning Product 使用自身的 Daily Earning Rate，Customer 不可修改。_避免使用_：客户收益比例、客户产品收益率

**Customer Earning Product Order（客户收益产品订单）**：Customer 一次购买 Earning Product 后形成的有期限记录。本金永久留在订单中；只有已产生的 Earning Balance 可以转出。_避免使用_：Device Order、Investment Order

**Product Order Number（产品订单号）**：由服务端生成、全局唯一且不可变的 Customer Earning Product Order 展示标识。代码使用 `orderNo`，它不编码 Customer、Product 或日期语义。_避免使用_：Transaction Number

**Customer Earning Product Ledger Entry（客户收益产品流水）**：订单的一次 `TRANSFER_IN`、`EARNING` 或 `TRANSFER_OUT` 的仅追加记录。它保留不可变的订单、Customer、Product 和 Product Level 关联，并且与 Customer Balance Ledger 不同。_避免使用_：Device Fund Activity、Generic Transaction

**Earning Balance（收益余额）**：属于一个订单、尚未转入 Customer 可用余额的累计收益金额。它不包括订单本金。_避免使用_：Wallet Balance、Withdrawal Balance

**Purchase（购买）**：验证 Customer Payment Password、从 Customer 可用余额扣除 Earning Product 金额并创建 Customer Earning Product Order 的 Customer 操作。代码和 API 操作名使用 `purchase`。_避免使用_：Join、Activate、Subscribe

**Complete Work（完成工作任务）**：为一个进行中订单领取当前 Work Date 收益的 Customer 操作。全局 Work Schedule 允许时，每个订单和 Work Date 最多成功一次；代码和 API 操作名使用 `completeWork`，页面可显示“开始工作”。_避免使用_：Start Device、Activate Plan、Daily Check-in

**Work Schedule Time Zone（工作日程时区）**：Admin 配置、用于判断 Work Schedule 可用性和 Work Date、计算新订单到期点并确定 Complete Work 收益日期、默认为 `Africa/Lagos` 的 IANA Time Zone ID；持久化的时间线时间点仍为 UTC Instant。它独立于 Withdrawal Submission Time Zone，且绝不由 Customer 或 Customer Session 提供。_避免使用_：Customer Time Zone、Browser Time Zone、Server Time Zone、客户当地时区

**Work Date（工作自然日）**：一个 Customer Earning Product Order 在 Work Schedule Time Zone 的日历日期内最多 Complete Work 一次，相邻 Work Date 之间没有滚动 24 小时间隔。新的收益要求其 Work Date 严格晚于订单的 Last Earning Date，因此时区回拨不能重新产生较早日期的收益。_避免使用_：UTC Date、滚动 24 小时窗口、Customer Local Work Date

**Work Schedule（工作日程）**：默认周一至周六、允许所有 Customer Earning Product Order 在 Work Schedule Time Zone 每个选中日从当地零点至下一当地零点 Complete Work 的唯一全局 Allowed Weekdays 配置。全选表示每天允许，空集合表示暂停全部 Complete Work；不允许的日期不产生收益、不能之后补做，并且仍消耗订单的连续周期。_避免使用_：Product Work Schedule、Customer Work Schedule、产品工作日程

**Used Product（已被使用的 Product）**：历史上至少成功创建过一个 Customer Earning Product Order 的 Earning Product。已被使用是永久事实，会阻止删除 Product，并冻结其周期、金额和 Daily Earning Rate；名称、图片和状态仍可修改。

**Order Status（订单状态）**：Customer Earning Product Order 的派生生命周期状态：`endTime` 之前为 `IN_PROGRESS`，等于或晚于 `endTime` 时为 `EXPIRED`。`endTime` 是权威事实；状态不独立持久化。

## 推荐

**Referral Tier（推荐等级）**：Customer 的奖励费率等级，根据 Qualified Direct Referral 数量提升，并用于计算直接推荐人的 Deposit 奖励。等级包括 regular、gold、platinum 和 diamond；regular 的 Referral Tier Reward 费率为零。_避免使用_：Referral Reward Tier、Membership Tier、Benefit Tier、Invitation Benefit Tier

**Referral Tier Progression（推荐等级进程）**：从 regular 到 gold、platinum、diamond 的上升进程。每个新 Qualified Direct Referral 始终增加计数，但只有 Admin 明确启用后 Customer 才参与自动进程；新 Customer 和迁移后的存量 Customer 默认关闭自动进程。启用后，每次新增资格最多使 Customer 提升一个等级。_避免使用_：默认自动升级

**Managed Referral Tier（受管理推荐等级）**：由 Admin 维护的三个 Referral Tier 之一：gold、platinum 或 diamond。Regular 是 Customer 的隐式默认等级，不是受管理的等级记录。

**Qualified Direct Referral（合格直接推荐）**：由某 Customer 直接推荐，且任意金额的首次成功 Deposit 已完成的 Customer。每个 Customer 对直接邀请人的合格计数最多贡献一次。在当前范围内，已完成 Deposit 是最终状态。

**Invitation Code（邀请码）**：分配给 Customer、用于注册绑定的全局唯一六位数字代码。前导零有意义；`000000` 无效。_避免使用_：Referral Code、Invite Token

**Invitation Code Immutability（邀请码不可变性）**：Customer 的 Invitation Code 在创建时分配，不能通过 Customer 或 Admin 工作流修改。只有经过审计的例外数据修复才能纠正无效分配。

**Referrer（推荐人）**：Customer 不可变的直接邀请人，存储为 `referrerId`。它是直接邀请归属的唯一事实来源；三级关系记录由其派生。_避免使用_：`pid`、Parent Account

**Referral Relationship（推荐关系）**：从祖先 Customer 到被推荐 Customer 的一条派生祖先记录，层级恰好为 L1、L2 或 L3。祖先/被推荐人组合唯一，支持无需递归遍历的团队和奖励查询。

**Team Customer（团队客户）**：从某个祖先 Customer 的团队视角查看的被推荐 Customer。它是一个由祖先、被推荐 Customer 和层级共同标识的 `Referral Relationship` 投影，用于 Team Customer 分页。_避免使用_：Customer Team

**Customer Team（客户团队）**：一个 Customer 在 L1、L2 和 L3 层级拥有的全部 Team Customer 聚合。它是面向 Customer 的团队资源，而不是单个 Team Customer 关系。_避免使用_：Team Customer

**Referral Level Reward（推荐层级奖励）**：由 Deposit 提供资金，使用各关系层级配置费率，分别为充值人的 L1、L2 和 L3 推荐人计算的奖励。_避免使用_：Level Rebate、Level Commission

**Referral Tier Reward（推荐等级奖励）**：由 Deposit 提供资金，只使用充值人直接推荐人的当前 Referral Tier 费率为其计算的奖励。_避免使用_：Tier Rebate、Benefit Reward

**Deposit Completion（充值完成）**：由已验证 Collection Callback 或 Admin Deposit Completion 发起的一次性原子转换；它将 Payment Transaction 标记为已完成、将 Deposit 标记为已支付、增加 Customer 余额、记录余额账本、应用两种 Referral Reward 计划，并评估首次 Deposit 合格状态。重复完成尝试不能再次执行这些效果。

**Final Deposit（最终充值）**：资金、合格效果和 Referral Reward 均为最终状态的已完成 Deposit。当前范围没有 Deposit 退款或冲正工作流。

**Customer Balance Ledger（客户余额账本）**：Customer 余额变动的仅追加记录。条目永远不能更新或删除；每次余额变化都会原子创建一个新条目。

**Ledger Reference（账本引用）**：导致某条 Customer Balance Ledger Entry 的业务记录身份。条目类型决定该引用标识何种资源，同一类型和引用对一个 Customer 只能产生一次影响。_避免使用_：Generic Source

**Deposit Ledger Entry（充值账本条目）**：链接到 Payment Transaction 的收入条目。Deposit Principal 使用 `DEPOSIT` 类型；非零 Deposit Gift 使用独立的 `DEPOSIT_GIFT` 类型。

**Referral Reward Ledger Entry（推荐奖励账本条目）**：一笔 Referral Level Reward 或 Referral Tier Reward 的独立收入条目，链接到触发它的 Payment Transaction。两种计划绝不会合并为一个账本条目。

**Platform-Funded Referral Reward（平台出资的推荐奖励）**：平台在充值人的 Deposit Credit 之外计入的 Referral Level Reward 或 Referral Tier Reward。它绝不会减少充值人的本金、赠送金额或余额入账金额，也不存在单独的平台资金余额来阻止其结算。

**Reward Settlement Order（奖励结算顺序）**：Deposit Completion 期间，系统先计入 Deposit、记录首次 Deposit 合格状态、在达到门槛时提升直接推荐人的 Referral Tier，然后使用由此得到的当前等级以及该完成事务读取的最新已提交奖励费率配置，计算 Referral Level Reward 和 Referral Tier Reward。

**Referral Level Reward Rate（推荐层级奖励费率）**：由后端拥有的 Setting 值之一，决定 L1、L2 或 L3 Referral Level Reward 的计算费率。Mobile 通过 API 使用展示配置，不拥有 Setting Key。
