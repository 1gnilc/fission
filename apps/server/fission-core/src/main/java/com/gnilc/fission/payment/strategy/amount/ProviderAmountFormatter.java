package com.gnilc.fission.payment.strategy.amount;

import com.gnilc.fission.utils.FinancialAmountRules;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Exact Provider wire formatting without monetary rounding. */
public final class ProviderAmountFormatter {
    private ProviderAmountFormatter() {
    }

    public static String trimmed(BigDecimal amount, int maximumScale) {
        BigDecimal providerAmount = providerAmount(amount, maximumScale);
        return providerAmount.stripTrailingZeros().toPlainString();
    }

    public static String fixed(BigDecimal amount, int scale) {
        return providerAmount(amount, scale).setScale(
                scale, RoundingMode.UNNECESSARY).toPlainString();
    }

    private static BigDecimal providerAmount(
            BigDecimal amount, int maximumScale) {
        if (maximumScale < 0
                || maximumScale > FinancialAmountRules.STORAGE_SCALE) {
            throw new IllegalArgumentException("Provider amount scale is invalid");
        }
        try {
            return FinancialAmountRules.normalizeStorage(amount).setScale(
                    maximumScale, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Amount exceeds Provider precision", exception);
        }
    }
}
