# KakaPay NGN

接入范围为 NGN、卡卡通道 `15002`，Provider 值为 `kakapay`。

## 后台配置

在支付通道管理中选择 KakaPay，填写商户号、收款通道编码、转账通道编码和提供给该商户的密钥；原配置 `15002` 迁移后同时填入两个编码字段。代收、代付、代收查单、代付查单、商户余额查询的请求地址由 Provider 代码固定为：

```text
https://kaka126.com/api/v1/payment/
```

代收 `payMethod` 使用交易快照中的 `providerChannelCode`，回调按同一快照校验通道编码，代码不硬编码 `15002`。

五项操作使用同一商户密钥，分别填入现有操作密钥字段。商户配置不写入初始化 SQL。Callback URL 由现有 Payment Transaction 路由生成，代收和代付沿用各自的回调入口。

生产副本 `qint_0917` 使用一次性升级脚本 [`2026-09-17-qint-0917-to-kakapay.sql`](../../../apps/server/deploy/sql/upgrade/baselines/2026-09-17-qint-0917-to-kakapay.sql)，同时扩展 Provider 约束与新增提现联系方式，具体基线及执行步骤见 [部署 SQL](../../../apps/server/deploy/sql/README.md)。脚本不创建通道或银行记录，不改变角色和权限。

银行管理中选择 KakaPay 后导入 [`尼日卡卡代付银行编码.xlsx`](尼日卡卡代付银行编码.xlsx)。表格按 2026-09-17 读取的「尼日卡卡代付银行编码」页面生成，共 161 家银行，第一张表的 A 列为银行编码、B 列为银行名称，编码保留前导零。不要改用「尼日原生」银行表。

## 协议映射

所有外呼均为 HTTPS POST JSON，使用 `eventType` 区分操作：

| 操作     | eventType             |
| -------- | --------------------- |
| 代收     | `payin.order.create`  |
| 代付     | `payout.order.create` |
| 代收查单 | `payin.order.query`   |
| 代付查单 | `payout.order.query`  |
| 商户余额 | `balance.query`       |

签名将非空字段按 ASCII 字段名排序，以 `key=value&...` 拼接后直接追加密钥，计算 UTF-8 MD5 并使用小写结果。排除 `sign`；回调另外排除不参与签名的 `failReason`。同步响应没有文档规定的签名字段，通过 HTTPS 获取并校验可用的商户、订单和金额绑定。

代付 `name` 使用提现记录冻结的收款户名，`bankCode` 使用该次 Transfer Attempt 的 KakaPay 银行编码；`phone` 使用该笔提现冻结的真实区号和手机号拼接，`email` 随机生成 Gmail 邮箱。代收 `customerName`、`customerEmail`、`customerPhone` 使用 `AccountRandom` 生成，不要求先绑定提现账户。

`AccountRandom` 是静态工具类，提供 `AccountRandom.randomName()`、`AccountRandom.randomEmail()`、`AccountRandom.randomPhone()`，默认 Gmail 和 `234` + 10 位数字；重载 `randomEmail(domain)`、`randomPhone(dialCode)` 分别支持邮箱域名和受支持区号。每次组装请求时直接调用静态方法生成资料。随机字段不新增业务持久化列，实际发送报文沿用现有 Request Data 审计。

提现账户新增 `dialCode`、`phone`，只接受受支持区号及对应长度的 ASCII 数字；当前 `234` 要求 10 位本地号码，不接受加号、空格或 13 位完整号码。Server 的 `PhoneNumberRules` 是最终验证边界，Admin 和 Mobile 共用 UI 独立的 `CONTACT_PHONE_LENGTHS` 表单约束。Customer 注册、登录的手机号规则保持不变。提交提现时复制联系方式到收款资料快照，后台修改收款资料时记录修改前后值；活动代付期间不允许修改。

上述统一升级脚本只回填合法 Customer 手机号，删除不合法的已绑定账户以允许重新绑定，不修改历史提现。`qint_0917` 中 972 个已绑定账户会保留并回填 537 个、删除 435 个；不自动截断或转换其他长度的号码。旧提现收款资料没有手机号时，使用 KakaPay 前需在原有收款资料编辑中补充。源副本未执行升级。

权限范围沿用 `customer:withdrawal-account:manage` 的 `Customer → CustomerList → CustomerWithdrawalAccount` 菜单及账户查询、保存接口；`finance:withdrawal:review` 和 `finance:withdrawal:execute` 共用 `Customer → Withdrawal` 菜单及 `POST:/withdrawal-admin/page`、`POST:/withdrawal-admin/info/{id}` 查看收款手机号。收款资料编辑沿用 execute 角色的 `WithdrawalRecipient` 按钮和 `POST:/withdrawal-admin/recipient/{id}`。账户接口仍为 `POST:/customer/withdrawal-account/{customerId}`、`POST:/customer/withdrawal-account/save`，两处银行选择沿用 `POST:/payment-bank/list`。本次未新增访问目标或角色授权。

2026-09-17 早期协议联调使用开发商户验证：余额查询成功返回 `currency.NGN`；按现有最小充值档位 3,000 NGN、省略上述三项客户资料创建代收订单成功，返回平台订单号和收银台链接，未付款。该订单的代收查单成功返回 `waiting`、申请金额和零实付金额。随后使用 `AccountRandom` 实际生成姓名、Gmail 邮箱及 234 开头 13 位手机号，再次创建 3,000 NGN 代收成功；查单返回 `waiting`、实付 `0.00`，商户、订单和平台单号均匹配。没有执行付款。代付实际到账和公网异步回调仍需使用受控收款账户完成后续联调。

代收成功按 `realAmount` 创建 INITIAL Payment Sub-Transaction， `transactionId` 同时作为 Provider Transaction Number 和 Payment Number。等待中及失败的代收通知只记录回调日志。代付成功必须同时匹配申请金额和实际到账金额；代付失败进入现有 Transfer 失败结算流程，等待中不改变业务终态。成功、重复以及已记录的非终态通知响应 `ok`；无效、冲突和处理失败不返回成功确认。

查单的 `statusCode` 表示查询操作结果，`state` 才表示支付结果。代收查单文档未列出 `transactionId`，但实际 NGN 响应包含该字段：存在时校验并返回，按文档省略时保持为空，不使用本地订单号伪造 Provider 查询结果。余额只读取 `currency.NGN`，不将缺失 NGN 余额解释为零。

## 验证记录

2026-09-17 接入及联系方式调整已通过 `pnpm test`、`pnpm test:admin`、Admin/Mobile 类型检查、两端生产构建、格式和 lint 检查。完整 Server 验证使用 `env JAVA_TOOL_OPTIONS=-Dapi.version=1.44 pnpm verify:server`；该参数仅用于本机 Docker API 版本适配。格式与 lint 使用进程级 `GOMAXPROCS=2` 避免本机 Go 检查器崩溃，未更改规则或项目配置。最终交付版手机号迁移另行通过定向 MySQL 集成测试。

`KakaPayPaymentChannelStrategyTest` 与 `KakaPaySignerTest` 覆盖签名、请求格式、订单绑定、金额、状态、余额与 Callback 确认语义。 `CustomerFinanceSchemaIT.kakaPayIsAcceptedByFreshAndUpgradedSchemasWithoutLosingExistingRows` 验证新库、旧约束升级和重复执行； `DepositApiIT.kakaPayCallbackRoutesItsStoredSnapshotAndCreditsActualPaymentOnlyOnce` 通过公开 Callback 入口、真实策略和 MySQL 验证实际金额入账及重复通知幂等。

联系方式的格式与自定义域名由 `AccountRandomTest` 验证；账户绑定及后台保存的服务测试验证非法区号、长度和字符不会落库。`WithdrawalApiIT` 验证真实 HTTP 绑定、提现快照及修改日志；`WithdrawalTransferServiceIT` 验证 KakaPay 缺少真实手机号时不创建代付、重试沿用收款资料快照。`CustomerFinanceSchemaIT.withdrawalPhoneUpgradeBackfillsOnlyValidCustomerContactsAndPreservesHistory` 使用 MySQL 验证回填、清理和历史提现保留。

带 `#` 路由的 URL 回归在原先禁止 fragment 的候选代码下因 `URL_INVALID` 失败，保留充值返回地址与收银台地址的 fragment 后，同一命令通过：

```bash
mvn -f apps/server/pom.xml -pl fission-core -am \
  -Dtest='KakaPayPaymentChannelStrategyTest#collectionSendsNgnJsonAndBindsTheUnsignedHttpsResponse' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

最终候选另行通过全部 KakaPay 协议测试和上述公开 Callback 集成测试。Excel 已逐行通过 Admin 的 `parsePaymentBankWorkbook` 校验，编码前导零与来源一致。

## 对接来源

- [网关与测试说明](https://www.showdoc.com.cn/kk888/11559054811779823)
- [签名规范](https://www.showdoc.com.cn/kk888/11559054812663291)
- [交易币种](https://www.showdoc.com.cn/kk888/11559054813290373)
- [通道编码](https://www.showdoc.com.cn/kk888/11559054813477916)
- [代收下单](https://www.showdoc.com.cn/kk888/11559054814029976)
- [代收查单](https://www.showdoc.com.cn/kk888/11559054815666717)
- [代收回调](https://www.showdoc.com.cn/kk888/11559054816350039)
- [代付下单](https://www.showdoc.com.cn/kk888/11559054816653237)
- [代付查单](https://www.showdoc.com.cn/kk888/11559054818387540)
- [代付回调](https://www.showdoc.com.cn/kk888/11559054819276103)
- [余额查询](https://www.showdoc.com.cn/kk888/11559054819472515)
- [尼日卡卡代付银行编码](https://www.showdoc.com.cn/kk888/11559060626558311)
