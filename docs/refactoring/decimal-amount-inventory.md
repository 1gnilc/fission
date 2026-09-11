# BigDecimal 与金额字段盘点

状态：2026-09-11，代码基线 `1971d460`。范围为 apps/server、apps/admin、apps/mobile；本轮只盘点并登记第 17 项，不修改运行时代码或现有规则，不提前实施第 16 项。未读取生产数据库，Setting 的实际值以部署环境为准。

## 后续已确认方向（尚未实施）

用户明确内部普通业务金额应采用两位有效小数，并已确认在支付子交易中保存 `providerAmount`：保留 Provider 实际付款数值精度，与平台两位入账金额 `amount` 一起落库。前者用于付款事实、重复回调核对及对账，后者用于平台余额、流水和业务累计。两者在同一事务内保存，差额由相减得到，不冗余存储。

后续已确认逐笔HALF_UP到两位，赠金门槛、充值累计和返佣统一使用amount；零额保留成功付款、无资金变动和奖励、成功状态与资格按原流程执行，不补成0.01。历史数据迁移须基于实际影响确定。以下表格记录的是 `1971d460` 当前六位实现，不能误读为新的目标规则；ADR-0036已随实施改为两位平台金额与原始付款分离。下文仅为基线盘点。

统一职责、类型、工具去留与实施顺序见 [第16/17项联合设计方案](unified-money-design.md)。该方案尚未授权实施，以下保持现状盘点。

后续类型决定已进一步确认：引入decimal.js；金额、比例、手续费率等统一为后端BigDecimal运算、Vo注解输出string、前端string接收/编辑/提交和Decimal计算。第16/17项重合字段同步迁移。以下“比例number”等内容仅描述基线，不再是推荐目标。

## 阅读口径

“位数”分为整数位、有效小数位、存储 scale、JSON 输出和页面展示；这些不是同一项约束。BigDecimal 本身没有项目业务最大值，也不天然只有两位小数。

- **M6 = 99,999,999,999,999,999.999999**：DECIMAL(23,6) 的正向存储极限，17 位整数、6 位小数；列类型本身还允许负值，是否非负由 CHECK 和业务约束另定。
- **M2 = 99,999,999,999,999,999.99**：同样保留 17 位整数，但有效小数不超过 2 位时的最大值。
- **M0 = 99,999,999,999,999,999**：整数金额的最大值。
- DECIMAL(5,2) 的类型容量是 -999.99～999.99，但当前百分比业务范围更小。
- 下表闭区间包含端点；“无独立上限”表示本层未单独校验，不能解读为任意金额都能最终保存。
- 有效小数通常在去掉尾零后计算，所以 `1.2300` 可以属于两位小数；Provider 文本协议可能直接限制字符位数。

基线ADR曾采用六位平台金额；[ADR-0036](../adr/0036-separate-platform-amounts-from-provider-amounts.md)现已按用户确认修订，当前目标以主spec为准。

## 业务字段与有效约束

同义 BO、VO、DTO、查询投影在表中按业务字段合并；每个实际声明和 27 个 SQL 列见 [完整字段索引](decimal-amount-field-index.md)。SQL 列范围不替代本表业务范围。

| 场景与字段 | 有效小数 / 整数位 | 最小值 | 最大值 / 关系 | 持久化或特殊说明 |
| --- | --- | --- | --- | --- |
| Customer.balance | ≤6 / ≤17 | 0 | M6；支出还需余额充足 | DECIMAL(23,6)，余额变动校验结果容量；SQL 此表未以金额 CHECK 独立约束非负 |
| Customer.depositTotal、withdrawTotal | ≤6 / ≤17（存储） | 正常累计从 0 开始 | 单行存储 M6；累计不等于单笔限额 | depositTotal 可累计真实 Collection 的六位金额；withdrawTotal 来源为整数提现 |
| CustomerBalanceAdjustmentDto.amount | ≤2 / ≤17 | 0.01 | M2；扣减受当前余额限制 | 输入调整量始终正数，由动作表达加减；入账补齐六位 |
| DepositAmountOption.amount、Deposit.principal | ≤2 / ≤17 | 0.01 | M2 | DepositAmountRules.parse(positive=true)；数据库允许六位但业务只接受两位 |
| DepositAmountOption.gift、Deposit.gift | ≤2 / ≤17 | 0 | M2 | 同一解析规则的非负分支；不能和正金额混成同一最小值 |
| Deposit.paidAmount | ≤6 / ≤17 | 初始 0 | 单行 M6；真实成功付款累加 | 不是 principal 的别名，不强制等于本金 |
| PaymentTransaction.amount | Collection 发起≤2；Transfer=0 / ≤17 | Collection 0.01；Transfer 1 | 分别 M2 / M0，且取自所属业务快照 | 一个 SQL 列承接两种 operation，不能只按字段名 amount 定精度 |
| PaymentSubTransaction.amount、Collection 应用命令 amount | Collection≤6；Transfer=0 / ≤17 | Collection 0.000001；Transfer 1 | M6 / M0；Transfer 还需匹配本次交易 | Provider 可能更严格，见接入表；零值不构成有效子交易 |
| PaymentChannel.availableBalance、查询结果 availableBalance | ≤6 / ≤17 | 0 | M6 | 可空表示尚无余额快照；更新入口要求非空非负，Provider 查询有独立格式 |
| MchBalanceQueryResult.totalAmount、frozenAmount（及对应响应） | Provider解析决定，本地没有统一scale约束 | 本地未统一施加非负约束 | 无统一业务最大值；不落金额快照列 | Provider不提供时允许null；PaymentQueryService只把availableAmount交给余额更新校验，其余直接形成查询响应，不能套用M6作为本层已校验事实 |
| CollectionOrderQueryResult.originalAmount、paidAmount；TransferOrderQueryResult.transferAmount（及对应查询响应） | Provider解析、等值匹配及后续应用决定 | 查询可能返回0；实际入账必须>0 | 不存在覆盖所有Provider的统一查询结果边界 | SHPay显式精度限制；其他adapter的BigDecimal解析本身不等于金额校验。继续应用为子交易时才受该写入边界约束 |
| WithdrawalAmountOption.amount、Withdrawal.amount | 0 / ≤17 | 1 | M0；提交另受 Setting min/max、客户余额等条件限制 | DDL 同时检查正数和整数；接受 1.00 但规范为整数 |
| Withdrawal.fee | 0 / ≤17 | 0 | 必须小于本次 amount，保证 netAmount>0 | amount×feeRate÷100，直接 HALF_UP 到整数元 |
| Withdrawal.netAmount / Transfer.amount | 0 / ≤17 | 1 | amount-fee；因此不大于 amount | DDL 检查差值关系及整数；构建 Transfer 和应用回调也有独立整数检查 |
| Setting.REG_GIFT_AMOUNT / regGiftAmount | ≤2 / ≤17 | 0 | M2 | Setting 值存文本；格式化为两位；不是 DECIMAL 列 |
| Setting.WITHDRAWAL_MIN_AMOUNT、MAX_AMOUNT | 0 / ≤17 | 1 | M0，且 max≥min | 种子值分别 1000、1000000，仅为初始化值，不是固定业务极限 |
| Product.amount、购买时 ProductOrder.amount | ≤2 / ≤10（产品配置） | 0.01 | 9,999,999,999.99 | DDL 产品金额 CHECK 同范围；订单快照沿用购买时金额 |
| ProductOrder.earnedAmount、earningBalance、lastEarning | 当前产出≤2；存储≤6 / ≤17 | 0 | 单行存储 M6；earningBalance≤earnedAmount | 累计值无另设统一业务上限；不得套用产品单价最大值 |
| ProductLedger.amount | 当前业务≤2；存储≤6 / ≤17 | 当前有效记录 0.01 | 单行存储 M6；取决于购买、领取、转出来源 | DDL 仅 amount>0，不能据此推断 DB 强制两位 |
| ProductTransferOutDto.amount | ≤2；入口未独立限制整数位 | 0.01 | 实际≤该订单 earningBalance；入口无固定最大值 | 服务先校验精度，再在事务中处理可用收益 |
| CustomerLedger.amount | ≤6 / ≤17 | 0.000001 | M6 | 方向字段区分收入/支出，amount 本身为正；部分业务来源只有整数或两位 |
| CustomerLedger.balanceBefore、balanceAfter | ≤6 / ≤17 | 0 | M6；与变动量及方向一致 | DDL 检查非负，业务负责一致变动 |
| Referral Level / Tier 实际奖励金额 | 2 / ≤17（落账） | 计算可为 0；0 不落账，最小非零 0.01 | 受 paidAmount 与 rate 决定，最终余额/流水容量约束 | paidAmount×rate÷100，HALF_UP 到两位 |
| Product 每次 Work 收益 | 2 | 0.01 | 本金×生效日利率÷100 的结果；落账受容量约束 | HALF_UP 两位后再 max(0.01)，最低收益是明确业务特例 |
| Deposit 查询 principalMin/Max | ≤2；无整数位上限校验 | 0 或 null | 本层无固定上限；max≥min | 查询条件不落库，不应直接照搬写入金额规则 |
| Withdrawal 查询 amountMin/Max | 0；无整数位上限校验 | 1 或 null | 本层无固定上限；max≥min | 页面 min=0 与 Server 正整数条件存在边界差异 |
| Ledger 查询 amountMin/Max | 本层未限制小数和整数位 | 0 或 null | 本层无固定上限；max≥min | 当前仅检查非负与区间关系，不能记录成“统一两位” |
| Statistics 所有 amount 汇总；Team 各级 totalEarned；ProductCustomerSummary 收益汇总 | 来源有效小数≤6，输出保留；无统一单行整数位上限 | 正向来源求和通常≥0 | 随匹配记录数增长，不应将 M6 当作聚合上限 | SQL SUM/Java 聚合结果不等于一个 DECIMAL(23,6) 持久化字段；差值类展示需保留有符号能力 |

主要证据： 存储规则（基线实现，现已删除）、 充值规则（基线实现，现已删除）、 提现规则（基线实现，现已删除）、 [余额变动](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/service/CustomerBalanceMovementService.java)、 [客户输入](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/service/impl/CustomerServiceImpl.java)、 [产品配置](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/service/impl/ProductServiceImpl.java)、 [产品订单](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/service/impl/ProductOrderServiceImpl.java)、 [奖励计算](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/service/ReferralRewardService.java)。

## BigDecimal 中的比例字段

| 字段 | 位数 | 最小值 | 最大值 | 特殊关系 / 输出 |
| --- | --- | --- | --- | --- |
| Product.dailyEarningRate | ≤2 小数；有效最大 3 位整数 | 0.01 | 100.00，包含 | Java BigDecimal；ProductVo 此字段未加 FormatBigDecimal，默认 JSON number |
| Customer.dailyEarningRateOverride | 同上 | 非空时 0.01 | 100.00，包含 | null 表示不覆盖产品日利率；输入是 String，由服务解析；不是零利率 |
| ReferralTier.rate：GOLD / PLATINUM / DIAMOND | ≤2 小数 | 第一档>0，即至少0.01 | 每档<100，即最多99.99 | 三档严格递增；因此同时满足时 GOLD≤99.97、PLATINUM≤99.98、DIAMOND≤99.99；后两档还分别≥0.02、0.03。这些是组合推导，非另设常量 |
| REGULAR 的响应 rate | 固定值 | 0 | 0 | 服务构造的基础等级，无对应可编辑 Tier SQL 行；响应明确 JSON number |
| Setting Referral Level L1/L2/L3 rate | ≤2 小数 | 0 | 99.99 | 各自<100；当前未发现三者递增或总和≤100的校验，不能与 Tier 严格递增关系混用 |
| Setting withdrawalFeeRate / feeRate | ≤2 小数 | 0 | 99.99 | 允许0；接近100时整数舍入可能导致净额不足，提现流程还须保证 netAmount>0 |
| Team.currentTierRate、各层返佣比例、WithdrawalSettings.feeRate、ReferralLevelRates.level1/2/3 | 沿用来源比例 | 来源决定 | 来源决定 | 是读模型或内部传递表示，不产生新的比例范围；费率输出部分仍是字符串 |

[SettingKeys](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/SettingKeys.java) 与 [ReferralTierServiceImpl](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/service/impl/ReferralTierServiceImpl.java) 分别拥有当前范围。Tier 的 SQL CHECK 允许0，但整组业务校验从 previousRate=0 开始严格递增，实际上不允许编辑档位为0。不能只读 DDL 得出相同结论。

## Provider 金额的特殊情况

以下是本项目 adapter 的当前实现，不是对 Provider 最新外部文档或线上能力的承诺。

| 通道 / 方向 | 小数规则 | 上下限与表示 |
| --- | --- | --- |
| NekPay / WatchPay（MchMd5）Collection 发起 | 固定2位，UNNECESSARY | >0；沿用金额存储容量，超精度拒绝，不能四舍五入后再签名 |
| Suppay Collection 发起 | 最多2位，删除无效尾零 | >0；ProviderAmountFormatter 精确格式化 |
| SHPay Collection 发起 | 最多2位，删除无效尾零 | 沿用发起金额规则；签名文本由该 adapter 拥有 |
| SHPay Collection 回调 / 查询 transAmt | ≤4位有效小数 | 回调>0，查询解析允许0；都过17整数位/6小数位公共容量检查；四位时最大可表示值为99,999,999,999,999,999.9999 |
| Suppay Collection 回调 orderAmount | 原始文本最多2位 | 允许规范千分位逗号后再去逗号解析；正值与六位容量由应用子交易边界继续校验 |
| MchMd5 查询 decimal 解析 | BigDecimal 解析器本身无固定scale上限 | 不可把解析成功当成金额业务合法；依赖后续等值检查/应用和存储边界。该入口分散问题列入待办 |
| SHPay 商户 availableAmt 查询 | ≤6位 | ≥0，≤M6 |
| 其他商户余额查询 | adapter 各自解析，更新余额统一校验≤6位、≤17整数位、非负 | 可空快照不是零；缺失和0含义不同 |
| 所有 Transfer 发起及应用 | 整数 | >0，匹配本次 Transfer；共享格式器自身不替代这些业务检查 |

ProviderAmountFormatter（基线实现，现已删除） 只管精确可表示性和 wire 格式；不能承担整个支付协议或把所有 Provider 限制改成同一个值。

## 前后端与展示

| 层 / 场景 | 当前处理 | 梳理结论 |
| --- | --- | --- |
| Server @FormatBigDecimal | 默认 JSON string；至少2位，保留更多有效位，不舍入 | 100.123400→"100.1234"，不是"100.12"；注解本身不施加最大值或六位上限 |
| Server 比例 number 特例 | Tier.rate / Team.currentTierRate 显式 writeAsString=false | 小范围比例与精确金额不能一律同类型；具体重复表示见字段索引 |
| WithdrawalConfigVo.amounts / DepositCatalogVo.Amount | 前者List<BigDecimal>通过contentUsing逐项序列化；后者嵌套amount/gift字段使用FormatBigDecimal | 集合元素和嵌套字段也属于金额契约，不能仅扫描顶层标量字段 |
| Admin utils/amount | 字符串正则≤17整数位、≤2有效小数；另有正整数规则 | 多位尾零接受，输入不经过浮点；规则与 Server 分散重复 |
| Admin 产品 amount 编辑 | number 控件，0.01～9,999,999,999.99，precision=2 | 与17位金额字符串方案不同；属于已存在传输/编辑差异，后续第16项需单独核对，不能把界面precision当精确十进制保证 |
| Admin 比例编辑 | 产品与客户覆盖上限100合理；Tier、返佣、手续费控件也可显示max=100 | 后者 Server<100，应核对完整表单校验和控件提示，不能仅改为全局max=100 |
| Admin 金额范围筛选 | 部分控件 number、min=0；无统一precision配置 | 和不同查询 DTO 的条件不一致，尤其提现Server要求正整数 |
| Admin Statistics | Intl.NumberFormat 最少2、最多6；支持有符号金额文本 | 展示规则不决定聚合最大值；后续核对每处调用是否保留精确字符串 |
| Mobile money.ts | string转BigInt六位单位做加减比较；无17整数位限制；禁止负结果 | 是计算/展示能力，不是完整输入范围校验 |
| Mobile 百分比收益预览 | 金额和rate先按两位解析，HALF_UP到2位 | 不能直接用于所有六位Collection金额；目前不得泛化为全金额计算器 |
| Mobile 提现手续费预览 | 整数本金×两位费率，直接HALF_UP到整数 | 与Server整数舍入一致，不能先舍入两位再舍入整数 |
| Mobile 普通金额展示 | 至少2位，保留至6位有效小数；提现专用展示去掉.00 | 与默认JSON的最少两位并不冲突，UI展示是独立规则 |

[Admin金额规则](../../apps/admin/src/utils/amount.ts)、 [Mobile金额计算](../../apps/mobile/src/utils/money.ts)、 [JSON序列化](../../apps/server/gnilc-common/gnilc-common-core/src/main/java/com/gnilc/common/jackson/FormatBigDecimalSerializer.java)、 [Statistics展示](../../apps/admin/src/views/dashboard/statistics-data.ts)。

## 第17项：BigDecimal 与金额规则统一管理（待设计、待实施）

用户要求：统一管理 BigDecimal 与金额规则，特殊字段的独立使用必须说明理由并单独设计。作为独立优化项登记，第16项字段类型对齐实施前先以本盘点明确数值语义；第17项编号仅为保持既有报告编号稳定，不代表必须等第16项之后讨论。

当前重复来源包括 FinancialAmountRules、DecimalRules、DepositAmountRules、WithdrawalAmountRules、SettingKeys、CustomerServiceImpl、ProductServiceImpl、ReferralTierServiceImpl，以及 Admin amount.ts、表单字面量、Mobile money.ts 和 Provider adapter。已存在公共规则，后续应在它们基础上确定拥有者，不能再并排增加另一套。

建议设计范围（尚未确认具体接口）：

1. 统一登记存储容量、有效精度、符号/上下限、端点包含关系、空值含义、舍入时点及模式、传输与展示格式；每个业务字段明确引用哪份规则。
2. 公共存储规则只负责17+6精确容量；两位输入、正整数输入、比例区间按真实语义管理。不要把金额和百分比都塞进一个默认scale=2工具。
3. 相同范围使用同一权威定义；数据库、Server、前端不能各自修改成不一致数值。具体采用常量、字段约束契约还是其他同步方式，留待实施spec，不预设代码生成框架。
4. 特殊项逐个登记拥有者、适用字段、不同原因、调用入口和验证证据：提现整数/手续费舍入、Work最低0.01、奖励两位舍入、Provider四位/两位文本及签名、REGULAR固定0、覆盖利率null、聚合无单行上限、查询范围不等于写入范围。
5. 明确现有语义差异是保留、修正文案还是修改业务；修改实际数值边界与舍入规则必须单独确认，不借“统一”改变结果。
6. 验收按每类边界的实际观察结果：下界/上界及相邻超界、尾零与超有效精度、舍入临界值、Provider签名前精确表示、前后端一致性。复用拥有者现有测试；不用字段数量或测试数量代替证明。

本轮发现与待核对事项：产品价格上限与普通金额不同；0与0.01以及100的包含关系不同；读查询缺少统一precision约束；聚合上限与单行上限不同；UI控件边界与服务校验可能不一致；部分原始Provider解析不直接带范围。以上应有明确处理结论，不能自动归类为必须删除的“特殊情况”。

## 盘点证据与限制

覆盖SQL全部27个DECIMAL列，Java生产源码中的BigDecimal字段/常量声明，以及前端API中金额、比例、余额、收益等命名字段。完整索引包含部分total计数字段，明确仅作为排查线索，不把它们算为金额；本轮无生产数据采样、无网络Provider验证。聚合的最大值由数据数量与查询表达式决定，未发现固定业务上限时如实标记，不虚构数值。

这是静态代码盘点与待办文档，不宣称已完成第16/17项的运行时迁移或每条链路的动态边界验证。附录中的普通局部BigDecimal计算值不另造“字段”，其运算与舍入规则归所属业务行；集合和方法参数继续沿用来源语义。
