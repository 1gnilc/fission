# 金额辅助功能 · 简化设计

状态：2026-09-11。按用户本轮指示重做设计，取代此前“Amount Rules”拆分方案。已进入实施，代码、依赖与迁移脚本已落地；实施与复评完成，未执行真实历史数据迁移。第16/17项联合类型与两位金额方向保持。

## 1. 目标结构

删除FinancialAmountRules、DecimalRules、DepositAmountRules、WithdrawalAmountRules、ProviderAmountFormatter五个类及旧导出引用；不建立对应的五个替代类。前后端各提供一份DecimalUtils/decimal：默认小数位常量、两个精度校验调用入口、六个无损格式化调用入口（指定或默认位数，返回数值或字符串）。完整代码统一记录于[工具代码与使用前后对照](decimal-utils-design.md)。

所有普通金额默认最多两位有效小数。运算与业务舍入直接使用BigDecimal/decimal.js；无损格式化与plain字符串输出通过用户指定的小工具复用原生API。原有业务上下限、整数提现、权限、事务和错误处理继续在已有业务方法内负责。

## 2. 前后端小工具

本轮明确新增format(value[,places])、toPlainString(value[,places])、toTrimmedString(value[,places])六种格式调用；两种hasAtMostDecimalPlaces校验继续保留。见 [完整Java/TypeScript代码](decimal-utils-design.md)，不在此重复维护代码样本。

后端工具调整到gnilc-common-core，供同模块JSON序列化器和业务模块共同使用，避免基础模块依赖fission-core。前端统一采用共享decimal.ts，配置、常量和辅助函数在同一出口，默认参数表达重载。Decimal对象不保留尾零，固定小数位文本必须通过toPlainString取得；两端均拒绝超精度，不能静默舍入。

## 3. 五个旧类具体去向

| 旧文件 | 删除后由谁完成现有必要行为 |
| --- | --- |
| FinancialAmountRules | 两位检查用DecimalUtils；必要补位用DecimalUtils.format，内部setScale(UNNECESSARY)；原存储容量检查留在已有写入验证中，不静默丢掉 |
| DecimalRules | 有效小数判断用新工具；String解析直接new BigDecimal；原始文本语法约束留在需要它的请求/表单入口 |
| DepositAmountRules | Deposit已有验证方法直接解析、检查精度/正数/非负/范围；不再经parse(value,positive)布尔分支工具 |
| WithdrawalAmountRules | 提现金额检查调用精度重载0并检查正数；手续费在实际提现业务方法内直接BigDecimal计算 |
| ProviderAmountFormatter | fixed/trimmed文本在各adapter当前实际签名/发送位置直接setScale/toPlainString/stripTrailingZeros，不公开全局协议格式工具 |

删除类是收回其必要行为，不是删除业务校验。源码替换后须核对完整旧引用链，删除没有独立价值的测试专用包装。

## 4. 调用方式

### 普通金额与比例的有效小数

```java
Preconditions.checkArgument(
        DecimalUtils.hasAtMostDecimalPlaces(amount),
        existingMessage);
```

如业务要求金额为正，再使用amount.signum()>0；比例允许100还是必须小于100，仍用compareTo按已有业务规定判断。

### 确实需要固定两位时

```java
BigDecimal amount = DecimalUtils.format(value);
```

无需为了数据库列是两位就在每次读写、每次加减前后都补位。有效精度、SQL列定义与Vo输出共同遵循两位标准即可；只有具体使用位置需要固定scale时才调用setScale。普通输入不能用HALF_UP把超精度值变成合法输入。

### 提现整数与手续费

```java
boolean validAmount = amount != null
        && amount.signum() > 0
        && DecimalUtils.hasAtMostDecimalPlaces(amount, 0);

BigDecimal fee = amount.multiply(feeRate)
        .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);
BigDecimal netAmount = amount.subtract(fee);
```

放在实际提现计算方法内；保留净额>0、余额充足等原业务判断。不为了一段公式继续维护WithdrawalAmountRules或新建手续费工具类。

### 外部协议特殊精度

SHPay接收付款时明确使用hasAtMostDecimalPlaces(providerAmount,4)。其他adapter采用其当前真实协议位数，各自说明原因，不将外部精度升级为全系统默认。

以用户提出的一位发送格式为示意（不是现有通道事实）：

```java
String requestAmount = amount
        .setScale(1, RoundingMode.UNNECESSARY)
        .toPlainString();
```

如当前协议要求去尾零，使用toTrimmedString(value, places)，在调用处明确协议位数。是否允许舍入必须由真实协议或业务决定；不能因为要求一位就默认丢弃第二位。调用数量少、无独立复用职责时不另抽工具。

## 5. 其余文件如何配合

| 位置 | 精简后的设计 |
| --- | --- |
| SettingKeys | 保留Setting文本编解码；解析直接BigDecimal，两位检查用唯一工具，范围在当前Setting定义中检查，格式文本直接toPlainString/setScale |
| FormatBigDecimalSerializer | 保留Vo注解字符串输出；使用BigDecimal原生API生成无损plain string，普通金额/比例输出两位，外部providerAmount保留实际有效精度 |
| PaymentSubTransactionApplication | providerAmount与amount同事务保存；首次入账在当前流程明确转换，幂等比较原值；不另造转换规则类 |
| Admin amount.ts | 不再建设可配置Amount Rule体系；删除自写算术与重复解析，直接decimal.js加现有表单字段约束；实际共享的精确展示才保留 |
| Admin统计/产品/查询 | string类型与控件同步修改；Decimal做精度/范围/计算，展示保持原有币种与parts需求；不在页面默认静默舍入 |
| Mobile money.ts | 删除手写BigInt引擎与算术转发；Decimal原生方法完成计算；真正的展示职责按实际复用保留 |
| Mobile提现 | 在提现现有流程内直接Decimal计算手续费/净额；同一页面已重复使用的计算可局部复用，不形成全应用规则层 |
| Provider接入 | 特殊位数与wire文本写在实际adapter处，只解释必要的协议原因 |

前端直接使用：

```ts
const amount = new Decimal(rawAmount);
const valid =
  amount.isFinite() && amount.decimalPlaces() <= DEFAULT_DECIMAL_PLACES;
const whole = amount.isInteger();
const total = amount.plus(gift);
```

前端共享本轮明确要求的默认常量、校验和无损格式化入口，以及已确认的Decimal配置；整数和算术继续用库API，不再扩充其他同义工具。两位是普通业务的默认约定，库的总有效数字precision另按真实运算范围配置。

## 6. 保持与已确认事项

- 金额/比例BigDecimal运算、Vo注解输出string、前端string接收和Decimal计算保持，第16/17同字段链同步交付。
- 普通平台金额两位、providerAmount独立保存外部事实保持。
- 原17位整数容量、产品更窄上限、提现整数、比例不同端点仍保留有效校验；新工具不承担这些条件。
- 原始文本Dto若需要语法证据可保留String，进入运算前解析BigDecimal；不为类型整齐丢掉原约束。
- 人工完成充值当前接受外部付款精度，仍需走providerAmount路径；外部事实不能被普通两位输入工具截断。
- Collection入账已确认每笔唯一付款独立HALF_UP到两位，赠金门槛、充值累计和返佣统一使用amount；零额仍保存成功付款、跳过资金流水和奖励并保留原成功状态/资格逻辑。真实高精度历史数据迁移须先读取实际影响，不能擅自有损处理。
- 这份设计替代之前保留FinancialAmountRules/WithdrawalAmountRules/ProviderAmountFormatter和新增通用输入规则引擎的提议。

完整类型与交付计划见 [第16/17项联合方案](unified-money-design.md)，历史现状见 [字段盘点](decimal-amount-inventory.md)。本轮未提交，验证与交付状态以主spec为准。
