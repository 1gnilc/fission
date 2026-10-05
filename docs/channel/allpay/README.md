# Allpay NGN

协议来源为同目录 [Allpay-kk-Nigeria-API.pdf](Allpay-kk-Nigeria-API.pdf)。Provider 值为 `allpay`，展示名称为 Allpay。

## 已确认范围

本次完整接入充值和提现，覆盖代收初始化、代付下单、两类回调、两类查单和商户余额查询，复用现有支付管理与权限。

用户提供的 API 基址为 `https://qualityintekk.nigeriaall.com`。真实商户密钥通过现有支付通道配置管理，不写入源码、文档、测试或部署 SQL。

## 协议事实

主动请求使用 POST JSON，请求头 `account` 为商户后台登录账号，语义对应现有 Merchant ID。文档未定义 Collection Channel Code、Transfer Channel Code 或 Provider App ID。

| 操作       | 路径                                  |
| ---------- | ------------------------------------- |
| 代收初始化 | `/kk/api/v2/repay/init`               |
| 代付下单   | `/kk/api/disbursement`                |
| 代收查单   | `/kk/api/repay/single/summary`        |
| 代付查单   | `/kk/api/disbursement/single/summary` |
| 商户余额   | `/kk/api/merchant/balance`            |

每次外呼的 `timestamp` 使用当前请求时间，包括重试；交易最初的 Initiated At 仍保留在业务快照中。代收 `customerName` 沿用 `AccountRandom` 生成，代付使用提现快照中的真实户名、账号及 Allpay 银行代码。

下单使用 `orderId` 表示商户订单号，响应 `transactionId` 表示通道流水号；代收同时返回收银台 `url`。查单使用 `merchantRef` 或 `id` 二选一，分别对应商户订单号和通道流水号。

正文参数按字段名升序拼接为 `key=value&...`，追加 `&key=<secret>`，计算小写 MD5。排除 `sign`、空白值和数组；文档特别将全角空格、制表符、换行符列入空白。通知有签名，同步响应没有文档定义的签名字段。

查询状态为 `0` 排队、`1` 成功、`2` 失败、`3` 处理中；通知仅定义成功和失败。代付下单响应 `status=0` 表示受理排队。回调成功确认正文为大写 `SUCCESS`。回调仍应沿用现有快照验签、业务处理及持久化后确认机制，见 [ADR-0024](../../adr/0024-route-provider-callbacks-through-payment-transaction-snapshots.md) 与 [ADR-0035](../../adr/0035-model-provider-payments-as-payment-sub-transactions.md)。

代付金额至少 100 NGN，账号约束为 10 位，`narration` 最多 40 个英文字母、数字或空格。通道对超过两位小数的代付金额进行四舍五入；当前平台 Transfer 使用整数 NGN，无需增加取整行为。低于最低金额的请求可在外呼前通过现有明确未发送失败流程处理，不改变平台全局提现门槛。

文档没有银行列表查询 API。附录提供 161 个银行代码，代码包含前导零，必须保持字符串。在支付银行管理中选择 Allpay，导入 [尼日利亚代付银行编码.xlsx](尼日利亚代付银行编码.xlsx)。首表 A 列为银行编码、B 列为银行名称，保持 PDF 中的银行名称，不推断与其他 Provider 的银行对应关系。

## 接入决策与验证边界

- **通道身份（已确认）**：以 Payment Provider 与 Merchant ID 作为 Allpay 通道唯一身份，Collection Channel Code、Transfer Channel Code、Provider App ID 均为空。通道校验、数据库约束和代付请求约束同步适配；不将商户号复制为虚构通道编码。见 [ADR-0047](../../adr/0047-identify-merchant-only-payment-channels.md)。
- **实收金额（已确认）**：用户确认成功代收通知的 `amount` 是实收金额，允许少付或多付。按此金额创建 INITIAL Payment Sub-Transaction；`transactionId` 同时作为 Provider Transaction Number 与 Payment Number。查单保留 `amount` 为申请金额、`actualAmount` 为实收金额，只提供证据而不自动结算。
- **签名样例**：PDF 没有可独立验证的签名向量，也未明确数字 `500` 与 `500.00` 的签名表示。实现验证需要区分本地协议测试与通道真实验签证据。

## 文档矛盾的读取依据

- 代付账号以字段表的 10 位约束为准，不能照抄仅 8 位的示例。
- 代付通知 `destinationBankName` 与 `destinationAccountNumber` 的中文说明互换；字段名和示例分别表示银行名称与银行账号。
- 查单按字段表二选一发送订单标识，不照抄同时给出两者的示例。
- 请求时间戳按文字约束使用 Unix 毫秒值，不照抄位数异常的示例。

## 验证状态

2026-10-04 使用提供的商户完成一次只读余额请求：HTTP 200、`code=0`、商户身份匹配、余额 `0.00`，验证了请求头 `account`、毫秒时间戳及仅签正文的签名方式。没有创建真实订单或执行资金操作；真实支付及公网回调仍未验证。数字回调的签名解析保留原始小数表示，不经浮点值重建。

协议测试覆盖发起前校验、请求字段、独立签名向量、响应状态与订单绑定、金额精度、限频及回调确认。真实 MySQL 和公开 HTTP 测试覆盖商户唯一、无编码快照、升级重跑、少付/多付入账、赠送门槛、商户及密钥快照、重复通知幂等。银行 Excel 已通过实际 Admin 导入解析器逐行比对，161 条编码与名称全部匹配。

本次通过 `pnpm test`、`env JAVA_TOOL_OPTIONS=-Dapi.version=1.44 pnpm verify`（含 16 项全栈浏览器测试）、Admin 类型检查和生产构建、`pnpm format`、`pnpm lint`。Docker API 参数和格式工具的 `GOMAXPROCS=2` 均为本机进程级设置，没有修改应用配置。

完整验证后，补充了一小时前创建的交易发起请求这一时间戳用例。初版因为沿用交易的 Initiated At 而在代收、代付两项测试中失败；改用当前 Clock 后，下列同一命令的 46 项策略测试全部通过（`before -> FAIL 2`，`candidate -> PASS`）：

```bash
mvn -f apps/server/pom.xml -pl fission-core -am \
  -Dtest=AllpayPaymentChannelStrategyTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

最终时间戳修正另行通过 Allpay 签名、策略、通道校验、代付请求、回调快照定向测试，以及 `DepositApiIT#allpayCreatesOrderAndCreditsSignedActualAmountOnce` 的两项真实 MySQL/HTTP 回归。最后再次通过格式、lint 和 Admin 类型检查；完整浏览器套件没有因这项 Server 请求字段修正而重复执行。

## 收银台链接中的嵌套 hash 路由

2026-10-04 用户提供的成功下单响应包含 `code=0`、`transactionId`、`url` 和额外的 `ok=true`。Allpay 将带 `#/fund/deposit` 的 Mobile 返回地址原样拼接到收银台自身的 hash 路由中，形成两个未编码的 `#`。Java `URI.create` 因 fragment 内第二个 `#` 拒绝该响应，导致本地 Collection Initiation 被标记为结果不确定并关闭，尽管通道已经创建订单。

Allpay Adapter 仅将收银台第一个 `#` 之后的额外 `#` 编码为 `%23`，保留首个路由分隔符及现有百分号编码，并继续校验 HTTP(S)、主机及禁止 user-info 的 URL 规则。请求中的 `returnUrl` 保持原值；原始 Provider 响应审计保持原文。存储并返回给 Mobile 的 Checkout URL 使用可解析的 URI 表示，浏览器解码后的返回地址仍含原来的 Mobile hash 路由。

回归测试重放同结构响应，通过真实 Allpay 策略执行结果解析。修复前得到 `ALLPAY_COLLECTION_RESPONSE_INVALID` 和 `URISyntaxException`；修复后同一命令通过：

```bash
mvn -f apps/server/pom.xml -pl fission-core -am \
  '-Dtest=AllpayPaymentChannelStrategyTest#collectionAcceptsCashierFragmentContainingUnescapedReturnUrlFragment' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

2026-10-04 提交推送前，包含嵌套 hash 链接修复的最终版本重新通过 `pnpm test` 和完整 `pnpm verify`（16 项浏览器测试），以及格式、lint、全仓类型检查、Admin 生产构建和本地 Markdown 链接检查。

## 后台配置与部署

选择 Allpay 后填写商户号、标题、优先级和各操作密钥；两种通道编码及 App ID 不显示。五项操作使用通道提供的同一密钥时，仍分别填写收款、转账、代收查单、代付查单和余额查询密钥。编辑留空沿用现有保密更新规则；查询操作读取各自当前密钥，下单及回调使用交易快照。银行查询不受支持，不配置银行查询密钥。

现有库在完成双通道编码拆分后执行 [Allpay 升级 SQL](../../../apps/server/deploy/sql/upgrade/payment/2026-10-04-add-allpay.sql)。执行顺序见 [数据库升级说明](../../../apps/server/deploy/sql/upgrade/README.md)。脚本没有商户凭据，不自动写入银行或运行迁移。

权限沿用 `finance:payment-channel:manage`、`finance:payment-bank:manage` 及现有支付诊断与提现执行能力。通道增改、查单、余额、银行导入、公共回调均使用现有入口；没有新增 API、Permission、Menu、Button Menu 或 Role 授权。

已确认拒绝的响应码进入现有发起失败流程；重复订单 `12`、服务器问题 `16`、未知业务码和无法确定的响应保持结果不确定，不自动换单重发。代收失败仅记录通知；代付成功或失败校验金额后进入现有结算流程。业务应用或日志成功后返回 `SUCCESS`，无效、冲突或处理失败不确认成功。
