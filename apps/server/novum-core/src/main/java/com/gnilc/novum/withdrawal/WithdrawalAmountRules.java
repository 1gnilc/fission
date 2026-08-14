package com.gnilc.novum.withdrawal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Withdrawal 金额的规范两位小数合同。 */
public final class WithdrawalAmountRules {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})\\.[0-9]{2}");

    private WithdrawalAmountRules() {
    }

    public static BigDecimal parse(String value) {
        if (value == null || !DECIMAL_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Withdrawal amount");
        }
        BigDecimal amount = new BigDecimal(value).setScale(2, RoundingMode.UNNECESSARY);
        if (amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Withdrawal amount");
        }
        return amount;
    }
}
