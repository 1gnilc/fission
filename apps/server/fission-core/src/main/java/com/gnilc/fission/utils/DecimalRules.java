package com.gnilc.fission.utils;

import java.math.BigDecimal;

/** 财务输入共用的数值精度规则。 */
public final class DecimalRules {
    private DecimalRules() {
    }

    public static boolean hasAtMostTwoDecimalPlaces(BigDecimal value) {
        return value != null
                && Math.max(value.stripTrailingZeros().scale(), 0) <= 2;
    }

    /** 判断原始字符串表示的数值是否为正整数，不修改输入。 */
    public static boolean isPositiveInteger(String value) {
        if (value == null) {
            return false;
        }
        try {
            return isPositiveInteger(new BigDecimal(value));
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    /** 判断任意 Java 数值是否为正整数，浮点数仅用于边界校验。 */
    public static boolean isPositiveInteger(Number value) {
        if (value == null) {
            return false;
        }
        if (value instanceof BigDecimal decimal) {
            return isPositiveInteger(decimal);
        }
        return isPositiveInteger(value.toString());
    }

    /** 判断 BigDecimal 是否大于零且没有非零小数。 */
    public static boolean isPositiveInteger(BigDecimal value) {
        return value != null
                && value.signum() > 0
                && value.stripTrailingZeros().scale() <= 0;
    }

    /** 将正整数数值规范化为零位小数，非法值立即中断。 */
    public static BigDecimal normalizePositiveInteger(BigDecimal value) {
        if (!isPositiveInteger(value)) {
            throw new IllegalArgumentException("Value must be a positive integer");
        }
        return value.setScale(0);
    }
}
