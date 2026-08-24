package com.gnilc.fission.withdrawal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

import static com.gnilc.fission.utils.DecimalRules.isPositiveInteger;
import static com.gnilc.fission.utils.DecimalRules.normalizePositiveInteger;

/** Withdrawal 整数金额、手续费取整与规范输出合同。 */
public final class WithdrawalAmountRules {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?");

    private WithdrawalAmountRules() {
    }

    /** 接受零小数形式，并规范化为零位小数的正整数金额。 */
    public static BigDecimal parse(String value) {
        if (value == null || !DECIMAL_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Withdrawal amount");
        }
        BigDecimal amount = new BigDecimal(value);
        if (!isPositiveInteger(amount)
                || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Withdrawal amount");
        }
        return normalizePositiveInteger(amount);
    }

    /** 按百分比计算手续费，并在扣减前四舍五入到整数元。 */
    public static BigDecimal calculateFee(
            BigDecimal amount, BigDecimal feeRate) {
        if (!isPositiveInteger(amount)
                || feeRate == null
                || feeRate.signum() < 0) {
            throw new IllegalArgumentException("Invalid Withdrawal fee input");
        }
        return amount.multiply(feeRate)
                .divide(ONE_HUNDRED, 0, RoundingMode.HALF_UP);
    }

    /** 输出非负整数金额；用于 Withdrawal API，不改变其他资金业务精度。 */
    public static String formatWholeUnits(BigDecimal value) {
        if (value == null
                || value.signum() < 0
                || value.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Invalid Withdrawal amount");
        }
        return value.setScale(0, RoundingMode.UNNECESSARY).toPlainString();
    }
}
