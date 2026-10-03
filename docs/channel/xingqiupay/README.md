# XingQiuPay NGN

Provider 为 `xingqiupay`，交易币种为 NGN。协议来自 [XingQiuPay 官方文档](https://www.xingqiupay.com/docs)。

## 后台配置与升级

选择 XingQiuPay，填写商户号、字符串 App ID、各操作独立密钥。通道按 `(provider, appId)` 标识，不配置 `providerChannelCode`。凭证不写入代码、文档或初始化 SQL。

官方商户应用页面给出的默认 OpenAPI 根地址为 `https://openapi.xingqiupay.com/openapi`。各操作地址由 Provider 代码维护，后台无需填写：

| 操作     | 地址                                                   |
| -------- | ------------------------------------------------------ |
| 代收     | `https://openapi.xingqiupay.com/openapi/payin/create`  |
| 代付     | `https://openapi.xingqiupay.com/openapi/payout/create` |
| 代收查询 | `https://openapi.xingqiupay.com/openapi/payin/query`   |
| 代付查询 | `https://openapi.xingqiupay.com/openapi/payout/query`  |
| 余额     | `https://openapi.xingqiupay.com/openapi/balance`       |
| 银行列表 | `https://openapi.xingqiupay.com/openapi/payout/banks`  |

每次发起代收或代付前，使用该次快照中的网关、App ID 和操作密钥查询同目录的 `channels?currency=NGN`，选取响应中第一个币种为 NGN、方向匹配（或 `both`）的通道，将返回的 `channel_code` 原样传入下单 Body。不缓存编码，不随机切换；没有适用通道则不发送下单请求。动态编码保留在已有 Request Data 中，不新增配置或业务字段。通道发现是发起协议的一部分；查单、余额、银行列表使用 Provider 固定地址及各自独立配置的密钥。

银行查询先使用其独立查询配置获取代付通道，再将动态 `channel_code` 传入银行列表请求。沿用现有每 45 分钟的银行同步、按 Provider 选择首个完整配置来源、完整列表校验及原子覆盖流程。空列表、数量不完整、币种错误或请求失败不会删除现有银行映射。保留银行编码前导零，不从其他 Provider 推断编码。

已有数据库在完成 KakaPay 和银行同步升级后执行 [`2026-09-18-add-xingqiupay.sql`](../../../apps/server/deploy/sql/upgrade/payment/2026-09-18-add-xingqiupay.sql)。脚本仅扩展三张表的 Provider 及应用配置约束，不创建商户、银行、权限或凭证。新库使用现有完整初始化脚本。

权限沿用 `finance:payment-channel:manage` 的支付通道配置入口及 `finance:payment-bank:manage` 的银行配置入口；公共回调沿用既有代收、代付路由。本次无新 API、Permission、Menu 或 Role 授权。

## 协议行为

请求使用五个鉴权头：`X-App-ID`、`X-Secret-Key`、`X-Timestamp`、`X-Nonce`、`X-Signature`。签名是 `SHA256(appId + secret + timestamp + nonce + exactBody)` 的小写十六进制；GET 使用空 Body。每次请求生成新 nonce。鉴权头不写入请求审计，URL 不携带凭证。同步响应通过 HTTPS 获取，校验订单号、币种及金额；查单另外校验已冻结的平台订单号。

代收姓名、Gmail 邮箱与 234 开头的 13 位手机号复用 `AccountRandom`；代付户名、账号、银行编码、区号和手机号使用真实收款资料快照，邮箱随机生成。随机资料只出现在已有请求审计，不新增业务持久化字段。NGN 银行账号要求 10 位数字，真实联系方式要求 `234` 与 10 位本地号码。

代收沿用现有收银台链接流程，需要下单响应提供有效 HTTPS `payment_url`。文档允许部分通道只返回银行账号；这些响应不会被误报为已获得收银台链接，本次没有增加银行账号付款页面。

金额以 decimal 字符串传输和精确解析。下单最多两位小数。代收成功按回调 `amount` 实付入账，`order_amount` 必须匹配原下单金额；查单实付读取 `actual_amount`。代付结果以 `status` 为准：2 成功、3 失败，不能用 `audit_status` 或 `channel_status` 推断结果。同步下单成功仅表示已受理，不结算提现。

业务码 `50001`（已保留、结果未知）及 `40011`（同号订单已存在）保留不确定语义，不作为明确拒单、不自动切换通道或新建订单。文档明确的拒绝码才进入既有拒绝流程，未知错误码、网络错误和无法验证的同步结果保留不确定语义。查询结果沿用现有人工查询/对账流程，异步通知完成自动结算。

回调按原始 UTF-8 Body 字节验签：`SHA256(body + secret + X-Timestamp)`。验证头与 Body 时间戳一致、方向、NGN、商户订单号、已知平台订单号以及金额。文档未规定回调时效拒绝窗口，因此允许延迟补发，依靠既有 Payment Sub-Transaction 幂等。`trade_no` 同时作为 Provider Transaction Number 和 Payment Number。

代收 status=1 创建 INITIAL 成功支付；其他状态仅记录，支持关闭通知之后晚到的成功。代付 status=2/3 应用成功/失败，其余仅记录。已处理、重复和有效非终态通知返回 HTTP 200；签名或订单绑定无效返回 400、与已存在支付事实冲突返回 409、处理或日志失败返回 500。只有成功落账或落日志才返回 2xx。

## 联调状态

2026-09-18 使用提供的开发凭证完成只读网关请求。NGN 代收/代付通道查询返回 `50000`，余额查询返回 `40400`，明确提示商户未开通该币种；无通道编码的银行查询返回 `40000`，要求指定编码。需要平台核对应用绑定的商户及 NGN 开通状态后继续真实联调。没有发起真实代收订单或代付。

2026-09-22 通道方配置后，只读查询已返回可用 NGN 代付通道，银行列表返回 495 条完整记录。该批次包含三组相同 Symbol 的不同编码，以及两条名称/编码带尾随空格的记录。同步入口按 [ADR-0043](../../adr/0043-preserve-bank-identity-when-provider-support-changes.md) 整理名称、合并候选编码，并原样保留所选编码；优先保留仍有效的现有映射，否则采用返回顺序中的首条。按首次同步规则，这批数据对应 492 个银行映射。人工录入和文件导入继续严格校验。查询失败日志区分代付通道发现和银行列表阶段，保留受控诊断码；导入校验日志包含具体原因和行号，异常栈排除可能携带密钥、签名或原始响应的消息。

## 验证记录

2026-09-18 已通过 `pnpm test`、`pnpm test:admin`、Admin 类型检查、`pnpm format`、`pnpm lint` 及完整 `pnpm verify:server`。本机 Server 集成测试使用进程级 `JAVA_TOOL_OPTIONS=-Dapi.version=1.44` 适配 Docker；格式与 lint 使用进程级 `GOMAXPROCS=2`，未修改项目规则。没有执行全栈浏览器测试。

`XingQiuPaySignerTest` 使用独立 SHA-256 向量验证请求拼接和原始 UTF-8 回调字节。`XingQiuPayPaymentChannelStrategyTest` 验证动态通道发现、真实收款资料、鉴权头、完整银行列表、金额与订单绑定、查询状态、未知下单结果及回调 ACK 语义。共享 HTTP 测试通过本地 HTTP 服务验证鉴权头与原始 Body 的实际传输。

`DepositApiIT.xingQiuPayDiscoversChannelAndCreditsLateSignedCallbackExactlyOnce` 通过真实 HTTP、策略、回调路由和 MySQL，验证动态发现后下单、快照密钥、关闭通知后的成功入账及重复通知幂等。`CustomerFinanceSchemaIT.xingQiuPaySupportsApplicationSnapshotsAndUpgradePreservesExistingData` 在 MySQL 8.0.37 定向验证新库和升级路径，检查现有记录保留及重复执行；完整 Server 套件另在 MySQL 8.4 上通过。源生产副本未执行升级。

## 对接来源

- [认证与签名](https://www.xingqiupay.com/docs/overview/authentication)
- [金额与币种](https://www.xingqiupay.com/docs/overview/amount-currency)
- [错误码](https://www.xingqiupay.com/docs/overview/error-codes)
- [代收通道列表](https://www.xingqiupay.com/docs/payin/channels)
- [创建代收](https://www.xingqiupay.com/docs/payin/create)
- [查询代收](https://www.xingqiupay.com/docs/payin/query)
- [代付通道列表](https://www.xingqiupay.com/docs/payout/channels)
- [创建代付](https://www.xingqiupay.com/docs/payout/create)
- [查询代付](https://www.xingqiupay.com/docs/payout/query)
- [银行列表](https://www.xingqiupay.com/docs/payout/banks)
- [余额](https://www.xingqiupay.com/docs/common/balance)
- [异步回调](https://www.xingqiupay.com/docs/callback/async-notify)
