# DecimalUtils / decimal · 校验与无损格式化设计代码

状态：已实施；2026-09-12追加前端hasAtMostDecimalPlaces支持string输入，无法解析时抛出Decimal构造异常。Java接口保持原有BigDecimal参数。前端配置、常量及辅助函数已合并到decimal.ts，统一从@vben/utils/decimal导入。

## 1. 对外能力

| Java入口 | 前端调用形式 | 结果 |
| --- | --- | --- |
| hasAtMostDecimalPlaces(value) | hasAtMostDecimalPlaces(value) | 默认最多2位是否成立 |
| hasAtMostDecimalPlaces(value, places) | hasAtMostDecimalPlaces(value, places) | 指定位数是否成立 |
| format(value) | format(value) | 默认2位无损格式化，返回数值对象 |
| format(value, places) | format(value, places) | 指定位数无损格式化，返回数值对象 |
| toPlainString(value) | toPlainString(value) | 固定2位非科学计数法字符串 |
| toPlainString(value, places) | toPlainString(value, places) | 固定位数非科学计数法字符串 |
| toTrimmedString(value) | toTrimmedString(value) | 默认最多2位，去尾零的普通十进制字符串 |
| toTrimmedString(value, places) | toTrimmedString(value, places) | 指定最多位数，去尾零的普通十进制字符串 |

TypeScript用默认参数表达Java的重载调用方式，不复制相同实现。Java入参保持BigDecimal；前端hasAtMostDecimalPlaces接受Decimal或string，字符串在函数内部构造Decimal。其他格式化函数仍只接受Decimal，不增加number参数。普通金额、比例默认2位；外部原金额和协议文本在实际使用位置显式给位数。

## 2. 后端完整代码

建议位于gnilc-common-core的com.gnilc.common.utils包。FormatBigDecimalSerializer也在common-core；工具放在这里可供基础序列化器与fission-core共同调用，避免common-core反向依赖业务模块。原建议放在fission-core/utils的路径相应撤销。

```java
package com.gnilc.common.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class DecimalUtils {
    public static final int DEFAULT_DECIMAL_PLACES = 2;

    private DecimalUtils() {
    }

    public static boolean hasAtMostDecimalPlaces(BigDecimal value) {
        return hasAtMostDecimalPlaces(value, DEFAULT_DECIMAL_PLACES);
    }

    public static boolean hasAtMostDecimalPlaces(
            BigDecimal value, int decimalPlaces) {
        if (decimalPlaces < 0) {
            throw new IllegalArgumentException(
                    "Decimal places must not be negative");
        }
        return value != null
                && Math.max(value.stripTrailingZeros().scale(), 0)
                <= decimalPlaces;
    }

    public static BigDecimal format(BigDecimal value) {
        return format(value, DEFAULT_DECIMAL_PLACES);
    }

    public static BigDecimal format(
            BigDecimal value, int decimalPlaces) {
        if (decimalPlaces < 0) {
            throw new IllegalArgumentException(
                    "Decimal places must not be negative");
        }
        return value.setScale(decimalPlaces, RoundingMode.UNNECESSARY);
    }

    public static String toPlainString(BigDecimal value) {
        return toPlainString(value, DEFAULT_DECIMAL_PLACES);
    }

    public static String toPlainString(
            BigDecimal value, int decimalPlaces) {
        return format(value, decimalPlaces).toPlainString();
    }

    public static String toTrimmedString(BigDecimal value) {
        return toTrimmedString(value, DEFAULT_DECIMAL_PLACES);
    }

    public static String toTrimmedString(
            BigDecimal value, int decimalPlaces) {
        return format(value, decimalPlaces)
                .stripTrailingZeros()
                .toPlainString();
    }
}
```

format不负责正数、业务范围和语法；Java的UNNECESSARY拒绝非零小数损失。format/toPlainString要求非null数值；Vo的null由Jackson正常处理，不将null补成0。位数必须非负。

## 3. 前端完整代码

共享实现为packages/utils/src/decimal.ts，统一出口@vben/utils/decimal；两个应用从同一入口取得配置好的Decimal、默认位数常量及四个辅助函数。旧辅助文件和导出入口已删除，不保留兼容转发；仍使用独立clone，不修改全局Decimal.set。

```ts
import DecimalJs from 'decimal.js';

// Covers SQL DECIMAL aggregates (65 digits) and the current percentage products.
export const Decimal = DecimalJs.clone({ precision: 80 });
export type Decimal = DecimalJs;

export const DEFAULT_DECIMAL_PLACES = 2;

export function hasAtMostDecimalPlaces(
  value: Decimal | null | string | undefined,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): boolean {
  if (!Number.isInteger(decimalPlaces) || decimalPlaces < 0) {
    throw new RangeError('Decimal places must be a non-negative integer.');
  }
  if (value === null || value === undefined) return false;
  const decimal = typeof value === 'string' ? new Decimal(value) : value;
  return decimal.isFinite() && decimal.decimalPlaces() <= decimalPlaces;
}

export function format(
  value: Decimal,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): Decimal {
  if (!hasAtMostDecimalPlaces(value, decimalPlaces)) {
    throw new RangeError(
      'Value must be finite and fit the requested decimal places.',
    );
  }
  return value.toDecimalPlaces(decimalPlaces, Decimal.ROUND_DOWN);
}

export function toPlainString(
  value: Decimal,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): `${number}` {
  return format(value, decimalPlaces).toFixed(decimalPlaces) as `${number}`;
}

export function toTrimmedString(
  value: Decimal,
  decimalPlaces = DEFAULT_DECIMAL_PLACES,
): `${number}` {
  const decimal = format(value, decimalPlaces);
  return decimal.toFixed(decimal.decimalPlaces()) as `${number}`;
}
```

字符串输入如 `hasAtMostDecimalPlaces('100.1200')` 返回true，`hasAtMostDecimalPlaces('100.123')` 返回false；`hasAtMostDecimalPlaces('aaa124')`抛出Decimal原生解析异常，不捕获并改成false。null/undefined保持返回false；可解析的NaN/Infinity仍因非有限值返回false。非负整数位数检查保持，0位合法。

该函数只处理Decimal可解析性、有限性与有效小数位。金额原有十进制文本语法、正数/范围校验仍由业务输入拥有；不能因Decimal能够解析某种文本而放宽已有业务输入合同。调用处已有Decimal并还需比较或计算时继续传入该对象，避免重复解析。

decimal.js没有UNNECESSARY模式，先检查有限性和有效小数位，再调用toDecimalPlaces；ROUND_DOWN不会产生数值变化，因为超精度已经拒绝。toPlainString通过toFixed补尾零，不输出科学计数法。

toTrimmedString仍先通过format拒绝超精度，再输出去尾零文本。前端Decimal本身不保留尾零，使用toFixed(decimal.decimalPlaces())输出完整普通十进制文本，显式位数避免通用自动修复将无参数调用改成toFixed(0)；不使用可能输出科学计数法的toString()。该方法不处理币种、千分位或输入空白。

例如toTrimmedString(100.00)为"100"，100.10为"100.1"，100.12为"100.12"；100.123默认两位会抛错，显式指定3位才输出"100.123"。Java和TypeScript相同。

Decimal实例不保留尾零，format(new Decimal('100.1'))返回的对象.toString()仍是'100.1'；toPlainString返回'100.10'。不为模拟Java scale再增加对象包装。toDecimalPlaces不受全局总有效数字precision舍入限制；普通算术配置仍按联合计划验证。

参考：[decimal.js toDecimalPlaces](https://mikemcl.github.io/decimal.js/#toDP)、[toFixed](https://mikemcl.github.io/decimal.js/#toFixed)、[尾零说明](https://mikemcl.github.io/decimal.js/#faq)。

## 4. 后端使用前后

### 返回BigDecimal的已有固定scale位置

前：

```java
BigDecimal amount = value.setScale(2, RoundingMode.UNNECESSARY);
```

后：

```java
BigDecimal amount = DecimalUtils.format(value);
```

只有该位置确实需要固定scale才调用，不为所有字段读写或算术增加格式化。

### Setting文本编码

前：SettingKeys.validateAmount/validatePercentage先setScale(2)，format方法再toPlainString。

后：保持原语法、范围及组规则校验，然后在文本编码位置调用：

```java
return DecimalUtils.toPlainString(value);
```

整数金额Setting使用toPlainString(value,0)，保留原整数文本。Setting的HTTP响应改用BigDecimal Vo+注解，不把配置文本编码方法继续拿来拼Vo字段。

### Provider固定/去尾零文本

前：

```java
return ProviderAmountFormatter.fixed(value, 2);
```

后：

```java
return DecimalUtils.toPlainString(value, 2);
```

明确2表示实际发送协议位数。协议要求去尾零时：

```java
return DecimalUtils.toTrimmedString(value, 2);
```

保持原异常到Provider协议错误的映射：原format类可能将ArithmeticException转为IllegalArgumentException，删除后调用处需要仍按既有错误分类处理，不能改变可见响应或重试语义。

### FormatBigDecimalSerializer

前：

```java
return value.setScale(
        Math.max(minScale, meaningfulScale),
        RoundingMode.UNNECESSARY).toPlainString();
```

后（既定统一字符串输出方案）：

```java
int places = Math.max(
        DecimalUtils.DEFAULT_DECIMAL_PLACES,
        value.stripTrailingZeros().scale());
return DecimalUtils.toPlainString(value, places);
```

普通两位金额/比例自然输出两位，providerAmount保留更多真实有效位。业务有效精度校验先在所属输入/计算完成；serializer不把原金额强行舍入到两位。

### Vo响应调用

前：

```java
result.setFeeRate(feeRate.setScale(2).toPlainString());
```

后：

```java
result.setFeeRate(feeRate); // Vo为BigDecimal并标注FormatBigDecimal
```

不改成在Service调用toPlainString继续维护String Vo。

## 5. 前端使用前后

示例已通过所属输入语法/范围校验，下面只展示格式处理；Decimal构造失败和工具抛错由原表单错误路径处理，不转换成0。

### 金额输入规范化

前：Admin canonicalizeAmount中手动split、删除尾零、padEnd。

后：

```ts
const amount = new Decimal(rawAmount);
const submittedAmount = toPlainString(amount);
```

例如100.1200→100.12，100→100.00，100.123拒绝。

### 比例展示

前：

```ts
const rateText = rate.toFixed(2); // 旧rate:number
```

后：

```ts
const rateText = toPlainString(new Decimal(rate)); // 新rate:string
```

百分号与币种等界面内容仍由展示位置组合。

### 整数与特殊精度

```ts
toPlainString(new Decimal('100.00'), 0); // '100'
toPlainString(new Decimal('100.1256'), 4); // '100.1256'
toPlainString(new Decimal('100.12'), 4); // '100.1200'
```

### 确认舍入后的业务结果

提现仍明确计算：

```ts
const fee = principal
  .times(feeRate)
  .dividedBy('100')
  .toDecimalPlaces(0, Decimal.ROUND_HALF_UP);

const feeText = toPlainString(fee);
```

工具只补位和检查；不得用format替代业务舍入。Collection已确认每笔唯一付款HALF_UP到两位，该政策写在入账流程；上面代码对应已有提现整数舍入规则。

## 6. 前后端一致结果

| 输入 | 指定位数 | Java format.toPlainString | 前端format.toString | 两端toPlainString |
| --- | --- | --- | --- | --- |
| 100.1 | 默认2 | 100.10 | 100.1 | 100.10 |
| 100.1200 | 默认2 | 100.12 | 100.12 | 100.12 |
| 100.123 | 默认2 | 抛异常 | 抛异常 | 抛异常 |
| 100 | 0 | 100 | 100 | 100 |
| 100.1256 | 4 | 100.1256 | 100.1256 | 100.1256 |

两端异常类型按语言惯例不同，但均拒绝数值损失；不宣称Decimal对象能保留BigDecimal.scale。所有普通两位/特殊指定调用复用同一常量和方法，无新增Amount Rules体系。

## 字符串入参追加验证

2026-09-12：直接字符串、默认两位、指定0/6位、尾零、大额精确值和非法字符串异常由真实Decimal工具测试验证，14项通过。两应用typecheck、formatter、lint及仓库pnpm test通过。调用处只删除为精度检查临时构造Decimal的步骤，保留原有业务语法/范围验证及已解析对象复用；未修改Java接口。本次未提交、未推送。

## 前端单入口合并

2026-09-12按用户确认，将配置好的Decimal、DEFAULT_DECIMAL_PLACES及四个辅助函数统一到packages/utils/src/decimal.ts，调用者只使用@vben/utils/decimal。删除旧辅助文件和package export；测试迁到decimal.test.ts。同一文件的导入合并，不保留兼容转发。函数体、默认两位、字符串解析异常和无损格式化合同保持。

工具14项测试、两端类型检查、formatter、lint及Admin/Mobile生产构建通过；pnpm test完整通过，验证结果已同步本地复评报告。本批未提交、未推送。
