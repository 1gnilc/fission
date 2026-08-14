package com.gnilc.novum.deposit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Deposit 金额的规范两位小数合同。 */
public final class DepositAmountRules {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})\\.[0-9]{2}");

    private DepositAmountRules() {
    }

    public static BigDecimal parse(String value, boolean positive) {
        if (value == null || !DECIMAL_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Deposit amount");
        }
        BigDecimal amount = new BigDecimal(value).setScale(2, RoundingMode.UNNECESSARY);
        if ((positive && amount.signum() <= 0)
                || (!positive && amount.signum() < 0)
                || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Deposit amount");
        }
        return amount;
    }
}
