# DxPay NGN

Provider 为 `dxpay`，币种为 NGN，原配置通道编码为 `NGN201`，拆分迁移后两个编码初值相同，可按通道方要求分别修改。采用国际通道 V7 接口，不使用旧版或信用卡接口。

## 配置与部署

在后台支付通道选择 DxPay，填写商户号、收款通道编码、转账通道编码及各操作独立密钥。当前商户各操作使用相同密钥，仍分别填写代收、代付、代收查单、代付查单和余额查询密钥。凭证不写入代码、文档或初始化 SQL。请求地址由 Provider 代码维护：

| 操作 | 固定地址 |
| --- | --- |
| 代收下单 | `https://global-api.dx-sys.top/merchantinterApi/GJpaymentController/payment` |
| 代收查询 | `https://global-api.dx-sys.top/merchantinterApi/GJQueryController/query` |
| 代付下单 | `https://global-api.dx-sys.top/merchantinterApi/GJpayoutController/payout` |
| 代付查询 | `https://global-api.dx-sys.top/merchantinterApi/GJQueryController/query` |
| 余额查询 | `https://global-api.dx-sys.top/merchantinterApi/QueryYueController/yuequery` |

已有数据库完成 XingQiuPay 与 Provider 固定地址升级后，执行 [`2026-09-23-add-dxpay.sql`](../../../apps/server/deploy/sql/upgrade/payment/2026-09-23-add-dxpay.sql)。脚本只扩展支付通道、支付交易和银行编码三张表的 Provider 约束，可重复执行，保留全部现有记录。随后执行 [收款／转账编码拆分升级](../../../apps/server/deploy/sql/upgrade/payment/2026-09-24-split-payment-channel-codes.sql)，再使用双编码配置版本。应用不会自动执行迁移。本次未向本地开发库或生产库执行升级。

在支付银行管理中选择 DxPay，导入 [`尼日利亚代付银行编码.xlsx`](尼日利亚代付银行编码.xlsx)。第一张表 A 列为银行编码、B 列为银行名称，共 208 家银行，编码保存为文本。来源页面包含 269 条数据及两套编码；按本次确认只采用 `NR` 编码，例如 Zenith Bank 为 `NR0090`，不混入 `ZENITHB` 等另一套编码。保持文档原名，不根据相似名称推断或合并银行。此次不接入自动银行同步。

权限继续使用 `finance:payment-channel:manage`、`finance:payment-bank:manage` 及现有查单、余额和公共回调入口，无新 API、Permission、Menu 或角色授权。

## 协议行为

请求使用 HTTPS POST JSON、UTF-8、`version=V7`；`tran_datetime` 为 13 位 Unix 毫秒时间戳。下单金额为主币单位，最多两位小数。收款、转账分别选择对应配置编码，冻结到交易快照中的 `providerChannelCode`，供 `pay_type` 使用，不在策略内写死 `NGN201`。

签名按 ASCII 字段名排序，将所有非空字段以 `key=value&...` 拼接，追加 `&key=<secret>` 后计算大写 MD5，仅排除 `sign`。未知扩展字段也参与验签，不排除 `sign_type` 或 `signType`。现有 MchMd5Signer 的排除规则不同，DxPay 使用独立签名器，复用现有 HTTP、请求审计、回调日志和支付子交易应用能力。

代收 `product_info` 使用本地交易号，`redirect_url` 使用现有充值返回地址，支付链接读取响应 `yul1`。代收 `acc_name`、`pay_email`、`pay_phone` 使用静态工具类 `AccountRandom` 随机生成姓名、Gmail 邮箱及 `234` 开头的 13 位手机号。代付发送真实收款户名、账号、冻结的银行名称及本次交易冻结的 DxPay 银行编码，`pay_method=BANK`；`pay_email` 使用 `AccountRandom` 随机生成 Gmail 邮箱，`pay_phone` 不传。随机资料在组装请求时生成并参与签名，仅随现有 Request Data 保存，不新增业务持久化字段。银行名称沿用提现已有快照，无新增数据库字段。

同步响应在文档及实际余额响应中均无签名字段，通过 HTTPS 获取并校验可用的商户、订单号、平台流水号和金额绑定。下单 `code=0` 且状态为处理中或完成时仅确认受理，不直接结算提现；未知业务码、无法绑定的响应及网络异常保留结果不确定语义，不自动换通道重下。

回调使用 POST JSON，校验大写 MD5、商户号、本地交易号及已知平台流水号。`pay_serial_no` 同时作为 Provider Transaction Number 和 Payment Number。

- 代收 `0000` 按有效、正数的 `amount` 实际入账，不强制与下单金额相等。协议没有单独的原订单金额字段，因此不伪造原金额校验。少付或多付均沿用现有累计实付、赠送门槛、推荐奖励和幂等规则。`0001`、`0003`、`0005`、`0010` 仅记录通知，不入账、不自动冲正。
- 代付 `0000` 为成功，`0005` 为失败并退款，`0001` 为处理中。代付回调金额必须与本地代付金额相同，处理中不改变业务终态。
- 成功应用、重复及已记录的非终态通知返回 HTTP 200 和 `ok`；无效、冲突、处理或日志失败分别返回 400、409、500，不确认成功。

查单仅提供证据，不自动结算。代收查询成功时返回实际金额，原金额为空；`0010` 表示尚未确认成功，映射为 UNPAID，实付字段保持空。代付查询校验订单金额后返回相应状态。查单沿用现有订单限频，并使用当前独立查询密钥与当前时间戳。余额读取 `amount` 为可用余额、`frozen_amount` 为冻结余额，不把缺失字段解释为零。

## 联调与验证

2026-09-23 使用开发商户完成只读余额实测：HTTP 200、`code=0`，商户号匹配，可用余额和冻结余额均为零，验证了固定余额地址及签名规则。未创建真实代付、未付款，公网回调及真实到账仍需通道侧联调。

银行 Excel 已与网页 NR 数据逐行核对，并通过现有 `parsePaymentBankWorkbook` 解析器，208 条有效记录且无编码或银行 Symbol 冲突。

协议测试覆盖独立签名向量、V7 JSON 请求、响应绑定、不确定结果、金额与状态解析、回调验签和 ACK。真实 MySQL API 测试覆盖少付、多付、赠送门槛、密钥快照和重复回调幂等；结构测试覆盖新库、旧约束升级和重复执行数据保留；提现服务测试验证银行显示名称变更后仍使用冻结的名称。

2026-09-23 接入版本已通过 `pnpm test`、`pnpm test:admin`、Admin 类型检查及生产构建、`pnpm format`、`pnpm lint` 和完整 `pnpm verify:server`。Server 集成测试使用进程级 `JAVA_TOOL_OPTIONS=-Dapi.version=1.44` 适配本机 Docker，未更改应用配置。此次未运行全栈浏览器测试。

2026-09-24 补齐随机联系方式后，原实现因代收、代付缺少字段而在两项请求测试中失败；同一命令在补齐后通过。另通过全部 DxPay 协议、签名及 `AccountRandomTest`，并通过格式和 lint 检查。本次仅修改请求组装，未重跑完整 Server 集成套件。

## 文档来源

- [签名规则](https://www.showdoc.com.cn/3cvtr9781/11558643652882757)
- [代收下单](https://www.showdoc.com.cn/3cvtr9781/11558643657292750)
- [代收查询](https://www.showdoc.com.cn/3cvtr9781/11558643657982671)
- [代收通知](https://www.showdoc.com.cn/3cvtr9781/11558643658438432)
- [代付下单](https://www.showdoc.com.cn/3cvtr9781/11558643658913250)
- [代付查询](https://www.showdoc.com.cn/3cvtr9781/11558643658953043)
- [代付通知](https://www.showdoc.com.cn/3cvtr9781/11558643659332626)
- [余额查询](https://www.showdoc.com.cn/3cvtr9781/11558643676662734)
- [尼日利亚银行编码](https://www.showdoc.com.cn/3cvtr9781/11558643669203641)
