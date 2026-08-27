package com.gnilc.fission.deposit;

import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.FinancialAmountRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Deposit 金额的有效精度与规范存储合同。 */
public final class DepositAmountRules {
    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("99999999999999999.999999");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?");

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
        return FinancialAmountRules.normalizeStorage(amount);
    }

    /** Parses an exact positive Collection amount with canonical precision. */
    public static BigDecimal parseProviderAmount(String value) {
        if (value == null || !DECIMAL_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Collection amount");
        }
        BigDecimal amount = new BigDecimal(value);
        if (amount.signum() <= 0
                || !FinancialAmountRules.hasAtMostStorageScale(amount)
                || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Collection amount");
        }
        return FinancialAmountRules.normalizeStorage(amount);
    }
}
