package com.gnilc.novum.deposit;

import com.gnilc.novum.utils.DecimalRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Deposit 金额的有效精度与规范存储合同。 */
public final class DepositAmountRules {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?");

    private DepositAmountRules() {
    }

    public static BigDecimal parse(String value, boolean positive) {
        if (value == null || !DECIMAL_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Deposit amount");
        }
        BigDecimal amount = new BigDecimal(value);
        if ((positive && amount.signum() <= 0)
                || (!positive && amount.signum() < 0)
                || !DecimalRules.hasAtMostTwoDecimalPlaces(amount)
                || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Deposit amount");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }
}
