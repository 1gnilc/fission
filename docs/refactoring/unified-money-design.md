# 金额与小数统一重构 · 第16/17项实施 spec

状态：2026-09-11，用户已确认执行，实施完成、复评通过。代码基线1971d460。尚未提交/推送；真实历史数据未迁移。

本文是本轮方案和实施范围的唯一主spec。工具签名和完整设计代码以 [DecimalUtils代码附件](decimal-utils-design.md) 为准；[文件职责附件](money-file-design.md)补充迁移位置；[金额盘点](decimal-amount-inventory.md)与[字段索引](decimal-amount-field-index.md)仅记录基线事实，不代表新目标。此前比例number、自写BigInt、Amount Rules体系和未采用的工具方案均已撤销。

## 1. 已确认的目标

1. 普通平台金额默认最多两位有效小数，17位整数容量保持；不为了少数外部付款扩大全平台有效小数。
2. 金额、比例、手续费率、收益率等后端运算使用BigDecimal，Vo为BigDecimal并以注解自动输出JSON string；前端请求、响应、状态和完整编辑值采用string。
3. 前端项目自有浮点计算使用decimal.js；不先用Number/parseFloat/原生浮点计算，再交给Decimal修复。纯整数计数、分页和ID沿既定契约。
4. providerAmount独立落库保存外部真实付款数值，amount为两位平台入账数值，两者同事务保存，差额不冗余存储。
5. 删除FinancialAmountRules、DecimalRules、DepositAmountRules、WithdrawalAmountRules、ProviderAmountFormatter，不创建相同数量的替代规则类。
6. 前后端各一份小型DecimalUtils/decimal，提供默认小数位常量、两种校验调用及六种无损格式调用。加减乘除、业务舍入直接用BigDecimal/decimal.js。
7. 第16/17项重合字段在同一交付中同步处理数据库、Java类型、JSON、前端类型、控件、计算、展示和验证。
8. 命名表达业务用途，减少normalized等仅描述处理过程的名字；能直接赋值时不新增临时变量。

## 2. 执行授权与已确认决策

P1逐笔HALF_UP、P2统一amount、P3保留零额成功付款及原资格逻辑均已明确确认。用户已确认整体实施；有损历史数据迁移仍需独立决策。

| 编号 | 已确认内容 | 最终行为 |
| --- | --- | --- |
| P1（已确认） | Collection外部付款转两位amount | 每笔唯一付款独立HALF_UP到两位，保存原始providerAmount及入账amount；重复回调复用保存结果。累计相加已入账金额，不对原始付款合计再次舍入；政策留在入账流程，不放进DecimalUtils |
| P2（已确认） | 赠金门槛、充值累计、返佣基数 | 全部使用P1产生并保存的两位amount。Deposit.paidAmount累加amount，Customer.depositTotal增加amount，赠金按该累计首次跨本金触发，返佣按amount乘原比例再执行既有两位舍入；providerAmount仅保留外部付款事实和核对用途 |
| P3（已确认） | 转换为0.00的正付款 | 保存providerAmount>0、amount=0.00的成功Collection子交易；余额/金额累计不增加，不创建零额资金流水、不发赠金或返佣；INITIAL成功状态及首次充值资格按原流程推进，重复回调不重复产生任何效果 |

P3不采用0.01兜底。0.0049舍入后保持0.00；0.0050按HALF_UP自然入账0.01。只有Work收益继续保留原有最低0.01。零额INITIAL仍将Deposit置PAID、PaymentTransaction置COMPLETED；REPEAT保持原状态处理。标记已充值、首次符合条件的合格直推人数及可能的自动升级按既有资格流程执行，不能因零奖励跳过整个ReferralSettlement。统计成功付款/客户的数量按原成功事实筛选，金额增量为0。回调成功应答与原始事实幂等仍按既有成功路径执行。

原始高精度历史数据是否存在尚未读取；本spec不授权重新计算客户历史余额。执行中若检测到无法无损收窄的数据，先产出具体影响结果，再确认相应数据迁移。

## 3. 类型、精度与输入合同

| 数据 | Java / SQL目标 | JSON与前端 | 约束 |
| --- | --- | --- | --- |
| 普通平台金额 | BigDecimal / DECIMAL(19,2) | string，普通输出固定两位 | 原正数/非负/上限检查保持，产品价格仍0.01～9999999999.99 |
| 提现、Transfer金额 | BigDecimal / DECIMAL(19,2) | string，可隐藏.00显示 | 业务整数条件保留，手续费直接整数舍入 |
| 比例 | BigDecimal / 原DECIMAL(5,2)或Setting文本 | string，计算构造Decimal | 小数最多两位；0～99.99与0.01～100等端点分别保持 |
| 外部原始付款 | BigDecimal / provider_amount为DECIMAL(23,6) | string，保留有效位 | 保留现有外部已接受的六位容量；SHPay实际校验仍四位 |
| 外部商户余额/查询原始金额 | BigDecimal；现有快照容量保留 | string，原始精度 | 外部事实不等于Customer平台余额，显式指定精度或无损输出 |
| Long / bigint ID | 原类型 | string | 不因本次重构批量收窄 |
| threshold等已确认int计数 | Integer / int | number | 非金额纯整数不转换为BigDecimal |

有限小数与尾零：100.1200满足两位有效精度，100.123不满足；指定位数0合法。null仍为null，空输入不补成0，格式化函数不吞掉错误。

已有String Dto如DepositInitiateDto、DepositAmountOptionDto、WithdrawalSubmitDto在需要原始文本语法时保留String，运算前直接构造BigDecimal；已有BigDecimal Dto继续绑定前端decimal string。此为具体实施选择，避免统一Java输入类型导致空白、科学计数法等既有拒绝规则被意外放开。Bo与Vo业务数值统一BigDecimal，原始输入文本不冒充已解析数值。

前端String编辑与提交不反复Number/String转换；只有确有编辑内容差异才保留独立FormValues。外部Provider请求/回调类型以其真实协议为准，不擅自修改外部JSON number。

## 4. DecimalUtils / decimal确定接口

| 能力 | 默认调用 | 指定调用 |
| --- | --- | --- |
| 精度检查 | hasAtMostDecimalPlaces(value) | hasAtMostDecimalPlaces(value, places) |
| 数值对象无损格式化 | format(value) | format(value, places) |
| 固定位数普通文本 | toPlainString(value) | toPlainString(value, places) |
| 去尾零普通文本 | toTrimmedString(value) | toTrimmedString(value, places) |

- DEFAULT_DECIMAL_PLACES=2。Java八个public方法；TypeScript四个导出函数以默认参数支持八种调用形式。
- 后端放gnilc-common-core/src/main/java/com/gnilc/common/utils/DecimalUtils.java，使同模块serializer及fission-core共用，不反向依赖业务模块。
- 前端统一放packages/utils/src/decimal.ts，通过@vben/utils/decimal供两个应用使用。2026-09-12确认将配置与小型辅助函数合并；删除旧辅助文件及导出，不保留兼容转发，不引入Admin Store、locale或UI依赖。
- Java格式化使用setScale(places,UNNECESSARY)；前端先检查isFinite/decimalPlaces，再调用toDecimalPlaces，不允许任何数值损失。
- toPlainString前端调用toFixed(places)；toTrimmedString前端调用toFixed(decimal.decimalPlaces())，以当前有效位数输出全部小数，输出普通文本且不保留尾零。
- Decimal对象不保留BigDecimal.scale：format(100.1)的前端对象.toString()仍是100.1，固定两位文本必须使用toPlainString。
- 校验null返回false；格式化要求非空；负位数为非法参数；金额正负/容量/业务范围不放入工具。
- Java不增加String/Number/Double参数重载。2026-09-12追加确认：前端hasAtMostDecimalPlaces接受Decimal或string，内部构造Decimal，非法字符串直接抛出解析异常；超精度返回false。其他格式化函数仍只接受Decimal。不增加业务策略注册表、通用百分比运算器或Money包装对象。
- 不机械给每次读取/赋值/算术/入库增加format。只有输出或实际使用需要固定scale时使用。

完整代码与调用前后见附件，不再在多个文档复制实现。

## 5. decimal.js依赖与计算配置

在workspace catalog登记一个decimal.js版本并由共享包显式依赖；Admin/Mobile经统一共享出口使用配置好的Decimal。packages/utils/src/decimal.ts集中Decimal.clone配置、常量和辅助函数，不在页面调用Decimal.set。

本spec技术提案采用precision=80作为当前运算的总有效数字预算：普通输入最多19位，比例最多5位，其乘积不超过24位；外部金额23位与比例乘积不超过28位。对来自SQL的更大汇总，以数据库DECIMAL计算上限65位及当前有限比例运算预留余量。实施前后用真实计算链最大值验证，不称为无限精确，不把precision设为2。若实际表达式超过该推导范围，需明确调整统一配置及其证据，不静默截断。

[MySQL DECIMAL精度上限](https://dev.mysql.com/doc/refman/8.4/en/precision-math-decimal-characteristics.html)与[decimal.js配置](https://mikemcl.github.io/decimal.js/#precision)仅支持技术预算推导，不替代业务舍入。业务最终舍入显式写在实际业务方法内，工具禁止舍入。

前端直接使用Decimal的plus/minus/times/dividedBy/cmp/isInteger；不新增同义算术转发。现有手续费、收益等运算中间值不用number。图表必须接收number的最终显示adapter可转换，但tooltip/明细保留精确原始字符串，该number不回流业务计算。

## 6. 后端文件实施清单

| 文件 / 范围 | 实施动作 |
| --- | --- |
| 新DecimalUtils及测试 | 实现附件接口，使用实际BigDecimal；默认/0位/自定位数、尾零、超精度、负数、null、plain大数输出 |
| FinancialAmountRules、DecimalRules | 删除及全链引用清理；必要容量检查保留在既有写入验证位置，解析/计算直接BigDecimal |
| DepositAmountRules | 删除；本金、赠金原验证方法直接使用新工具和BigDecimal，不保留positive布尔工具分支 |
| WithdrawalAmountRules | 删除；整数校验、手续费和净额放回已有提现方法，保持直接整数舍入，不增加替代规则类 |
| ProviderAmountFormatter | 删除；固定文本用toPlainString(value,协议位数)，去尾零用toTrimmedString；保留原异常到协议错误的映射 |
| SettingKeys / SettingService | 配置文本编解码保留；有效小数用唯一工具，文本输出用对应工具方法；删除重复金额规范；Vo不再手工转字符串 |
| FormatBigDecimal / Serializer | 统一JSON string；清理writeAsString=false及无消费者开关；由默认常量与有效小数计算输出位数，再调用toPlainString |
| Customer / Team / Referral / Product Vo | 金额与比例全部BigDecimal并加注解，清除仅为输出而做的String字段及toPlainString；嵌套与集合元素同时覆盖 |
| Customer/Product/Referral业务 | 类型对齐，删除无目的补位，范围/Work最低0.01/返佣两位HALF_UP等既有业务保持 |
| PaymentSubTransactionApplication | 按第8节保存两种金额、比较原始事实、一次入账，保留父交易锁/事务/状态及调用顺序 |
| VerifiedPaymentSubTransaction及构造者 | amount按外部事实语义改名providerAmount，所有Provider/人工构造处/Transfer应用同步更新 |
| PaymentSubTransactionBo / DAO / Vo / XML | 新增providerAmount字段和映射；amount表示平台计入结果；相关详情证据响应一起对齐 |
| DepositCompletionDto / complete调用 | 人工补录外部付款amount明确为providerAmount；前后端请求字段同步，不将其输入限制误改成普通两位 |
| 查询Dto及验证 | 金额条件string前端提交，后端按当前输入用途解析；Ledger查询新增两位校验已随最终spec确认 |

DTO、命令字段名的以上具体改变已随最终spec确认；公共业务路由、权限和真实Admin认证身份不变，不混入其他命名重构。

## 7. 数据库逐列计划

基线共有27个DECIMAL列：24个金额列和3个比例列。目标为23个普通金额列收窄到19,2；1个外部商户余额保留23,6；3个比例列保持5,2；另加provider_amount。

| 表 | 修改为DECIMAL(19,2)的列 |
| --- | --- |
| nv_customer | balance、deposit_total、withdraw_total |
| nv_customer_ledger | amount、balance_before、balance_after |
| nv_deposit_amount_option | amount、gift |
| nv_deposit | principal、gift、paid_amount |
| nv_payment_transaction | amount |
| nv_payment_sub_transaction | amount |
| nv_withdrawal_amount_option | amount |
| nv_withdrawal | amount、fee、net_amount |
| nv_product | amount |
| nv_customer_product_order | amount、earned_amount、earning_balance、last_earning |
| nv_customer_product_ledger | amount |

例外与新增：

| 列 | 目标及理由 |
| --- | --- |
| nv_payment_sub_transaction.provider_amount | 新增DECIMAL(23,6)，保存当前已接受的外部付款原值；不是平台金额默认位数 |
| nv_payment_channel.available_balance | 保留DECIMAL(23,6)，是Provider商户余额原始快照，不是Customer余额 |
| nv_customer.daily_earning_rate_override | 保持DECIMAL(5,2)，nullable，原范围保持 |
| nv_product.daily_earning_rate | 保持DECIMAL(5,2)，0.01～100包含 |
| nv_referral_tier.rate | 保持DECIMAL(5,2)，整组递增规则保持，JSON改string |

现有default、索引、正数/非负/整数与关系CHECK一起核对。按P3仅允许成功Collection子交易amount=0，providerAmount仍>0；Transfer子交易仍要求amount>0。CHECK须显式区分payment_type为INITIAL/REPEAT且outcome为SUCCEEDED和payment_type为NULL的Transfer，防止SQL NULL逻辑意外放过零额Transfer。普通金额流水仍>0，不放宽所有CHECK。保持现有17位整数容量；更窄业务上限仍在原字段处。

新建DDL涉及08_customer.sql、11_customer_finance.sql、13_customer_deposit.sql、15_customer_withdrawal.sql、19_market.sql。已部署库必须有显式迁移脚本与只读预检，不能只改CREATE TABLE IF NOT EXISTS。

迁移顺序：先盘点23个待收窄列中非零第三至第六位及范围；保存原子交易amount到provider_amount；只有可以无损收窄的普通数据才执行相应变更。若有真实高精度历史数据，停止有损收窄并产出受影响字段/记录与余额流水关系报告，另定迁移。禁止分别ROUND所有余额和流水、重置真实业务数据或伪造补偿记录。单纯SQL列变更不保证多表一致性。

Provider渠道余额及原始查询结果的精度是明确外部事实特例，不能在JSON或页面的普通两位formatter里隐式舍入。

## 8. Payment应用一致性

1. 先保持原回调验签、交易号、Provider交易号、paymentNo等校验。
2. 原始providerAmount经过当前adapter允许的位数检查；应用层保持正值与外部容量；Transfer继续整数检查。
3. 查找既有子交易后，幂等/冲突比较providerAmount和原身份字段；保持“Provider后续确认人工记录”的现有分支。
4. 新Collection付款在当前应用流程中一次产生amount，P1控制明确业务舍入；不得调用无损format来替代舍入政策。
5. 同一事务保存providerAmount/amount，以及余额、流水、累计和相关原有状态写入。P2控制赠金/累计/返佣口径。
6. 重试复用既有记录，不重新转换或重复发奖。amount=0时跳过资金流水、余额和金额累计增量写入；保留成功状态、首次充值资格流程与原奖励零结果不落账行为，不能直接return跳过全部后续业务。
7. Transfer的外部金额与平台金额数值一致，保持整数；不会为了共用字段引入Collection舍入。
8. 付款事实不同但舍入结果相同仍是冲突；原始高精度值不能被覆盖成两位值。

父PaymentTransaction.amount仍是原交易发起金额，不另加父表providerAmount副本。原始回调证据继续保留，付款与入账两个字段是真实不同语义。

## 9. Admin / Mobile与共享文件

| 文件 / 范围 | 实施动作 |
| --- | --- |
| packages/utils/src/decimal.ts | 统一Decimal配置、常量、四个辅助函数与出口；使用独立clone，格式化禁止舍入，两应用共享 |
| packages/utils/package.json、workspace catalog/lock | 依赖与独立导出同步；不把新依赖仅放根目录依靠偶然提升 |
| Admin utils/amount.ts | 迁移实际调用后删除手写拆分/补零实现；语法与范围反馈留原表单，数值检查用Decimal/小工具 |
| Admin统计formatter | 默认普通金额两位；保持负值、大额汇总、币种parts和图表显示adapter；不把字符串先转Number做格式化 |
| Admin产品、Customer覆盖利率、Referral Tier、Setting | 金额/比例控件、类型、回填、提交、比较、显示全链string+Decimal；纯整数控件不变 |
| Admin充值/提现/Ledger查询编辑 | string输入；原可空、正数/非负及区间关系保持；Ledger小数限制为2已确认 |
| Admin人工充值完成 | 输入/请求名providerAmount，保留已有外部精度；实际入账显示与证据数据清楚区分，不复制第二套转换 |
| Mobile money.ts | 删除六位BigInt引擎、无调用函数和同义算术转发；对应调用转Decimal及小工具 |
| Mobile提现 | 手续费按既有规则直接整数HALF_UP，计算在实际流程中；两个真实调用点可局部复用，不创建Amount Rule类 |
| Mobile各金额页面/Team/产品 | 金额与比例string，计算Decimal，文本使用toPlainString/toTrimmedString；币种、分组、收支符号按真实展示职责保留 |
| 前端API声明与共享类型 | 全部实际JSON类型同步，不靠类型声明假装转换；不增加只为数字/string往返的Row/Update/FormValues |
| 第16项其余类型 | 以索引完成非金额字段复评，记录已对齐/必要差异/需修改，不把整数或时间误当金额 |

实际仍需要的币种/locale/parts展示可以复用纯展示实现，但不额外创建通用规则引擎、可选舍入配置或Decimal算术包装。旧代码删除后不留兼容转发、双精度解析或双份全局常量。

## 10. 工作顺序

| 阶段 | 产物 | 进入条件 |
| --- | --- | --- |
| S0 方案定稿 | P1–P3答案已写入本文，用户确认执行 | 已确认执行 |
| S1 基础能力与类型 | DecimalUtils、统一decimal模块；一组端到端比例字段迁移 | S0完成 |
| S2 数据预检与迁移准备 | 明确无损范围，DDL/迁移脚本与数据库验证 | 不做未批准有损历史数据变更 |
| S3 Payment与普通金额 | providerAmount链、P1–P3处理、23列普通金额与相应业务链 | 数据策略与业务政策均已定稿 |
| S4 前端全范围联动 | Admin/Mobile输入、计算、展示、API类型与后端对应 | 每个被改字段同批次可用 |
| S5 第16项收尾及复评 | 非重合项检查、引用清理、文档与验证 | 不能用金额完成代替第16项全范围复评 |

允许内部按真实依赖排序实现，但不交付半条类型链。没有用户后续明确要求时不提交、不推送、不创建PR。

## 11. 验证与完成标准

| 合同 | 最轻充分证据 |
| --- | --- |
| 工具默认2位、指定0/4位、尾零、超精度拒绝、plain/trimmed文本 | Java真实工具测试与TS真实Decimal工具测试，共用契约用例；不mock格式化结果 |
| Decimal与BigDecimal对象差异 | 数值相等、字符串固定/去尾零一致；不错误断言Decimal保留scale |
| null、NaN/Infinity、非法参数 | 覆盖实际前端解析与工具有限性合同；不把无效输入显示为0 |
| Vo金额/比例全部string，nested/list同样正确 | 真实Jackson序列化及选取实际HTTP响应；请求string绑定/文本解析合同 |
| 最大金额/比例乘法、现有聚合与计算precision | 精确期望结果，不仅比较两个都可能舍入的实现；不盲测巨大参数内存极限 |
| 两种付款金额及原始幂等 | 真实Payment应用/数据库测试，包含不同原值同入账值仍冲突、重复不重复记账 |
| 已选零额政策、赠金/返佣/累计 | 真实业务协作证据，特别区分资格化与零奖励，不用mock直接提供预期结论 |
| 数据库新建/迁移 | MySQL集成测试证明列、CHECK、providerAmount回填与无损预检；不依赖DB隐式舍入 |
| 前端输入/显示/提交 | 大额string、两类比例端点、整数提现、provider原始精度、非法输入反馈；使用真实业务页面与工具 |
| 旧代码清理 | 旧五类、旧引用/字符串绑定、自写BigInt金额和无调用工具全部移除；测试不保留旧实现 |

实施时运行仓库format/lint/typecheck，pnpm test、pnpm verify（含Server数据库及全栈浏览器），以及Admin/Mobile生产构建；按失败定位做必要重跑，不把检查失败降级忽略。没有UI或业务修改的本次文档整理仅做格式、链接与范围核对，不运行应用测试。

完成标准是数值/协议/业务结果与已选政策相符，工具集中且不重复，类型链完整；不以方法数/测试数/文件数替代证据。

## 12. 文档与交付清理

- 本文作为唯一主spec，附件各自只负责代码、逐文件映射、基线盘点。
- docs/refactoring/standards.md第15条已记录v1.5目标，历史rate:number仅在基线说明出现。
- 实施时修订ADR-0036与ADR-0035：两位平台金额/外部原始值分离、零入账仍形成成功付款与资格事实但无资金流水；词汇已随P1–P3同步，交付时再次核对。
- apps/mobile/AGENTS.md中Money条款目前仍指向旧BigInt金额工具，替换实现时同步更新指引；不保留与decimal.js目标冲突的执行规则。
- 业务响应与相关Setting文档同步；Provider外部协议事实不凭本次重构修改。
- 总纲HTML继续保存docs/.tmp并同步16/17状态；原统计复评报告保留原历史价值，不误标为本轮已通过。
- 禁止文档继续推荐已拒绝的Amount Rules、Number比例契约、自写BigInt或无职责算术包装。

## 13. 实施与验证结果

已完成本spec的代码、依赖、新建DDL和无损迁移脚本调整。普通金额两位、原始providerAmount、HALF_UP逐笔入账、amount统一基数和零额成功资格均已通过真实行为验证。

- pnpm test通过；新增Ledger查询精度用例、最终请求绑定与消息资源由后续聚焦测试通过。
- format、lint、check:type及Admin/Mobile生产构建通过。
- pnpm verify完成全量Server检查时，三个测试类仍使用旧六位预期或旧最小金额数据；其余检查通过。修订后，WithdrawalTransferServiceIT、CustomerLedgerMapperIT、CustomerBalanceMovementServiceIT均通过实际MySQL复验，ApplicationContextIT通过启动验证。未将首次非零退出记为一次全量命令成功。
- MoneyMigrationIT两项实际MySQL验证通过；DepositApiIT覆盖原始付款、并发累计、零额资格/状态、冲突、赠金和返佣口径。
- pnpm test:e2e通过全部7个浏览器流程。
- toTrimmedString的定向错误变体触发3个失败，恢复候选后6项通过，证明能够识别小数被误删的回归。

本机默认业务MySQL端口3306没有监听服务，真实历史库未连接、未迁移。现有库部署须先运行只读预检；若有非零分以下历史，仍按第7节单独决定数据方案。代码未提交、未推送。

[复评矩阵与验证说明](../.tmp/money-implementation-review.md)及[总纲HTML](../.tmp/architecture-refactoring-overview-20260907.html)按用户要求保存在docs/.tmp，不强制加入Git。
