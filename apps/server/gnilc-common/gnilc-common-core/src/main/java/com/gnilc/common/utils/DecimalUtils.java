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

    public static boolean hasAtMostDecimalPlaces(BigDecimal value, int decimalPlaces) {
        if (decimalPlaces < 0) {
            throw new IllegalArgumentException("Decimal places must not be negative");
        }
        return value != null && Math.max(value.stripTrailingZeros().scale(), 0) <= decimalPlaces;
    }

    public static BigDecimal format(BigDecimal value) {
        return format(value, DEFAULT_DECIMAL_PLACES);
    }

    public static BigDecimal format(BigDecimal value, int decimalPlaces) {
        if (decimalPlaces < 0) {
            throw new IllegalArgumentException("Decimal places must not be negative");
        }
        return value.setScale(decimalPlaces, RoundingMode.UNNECESSARY);
    }

    public static String toPlainString(BigDecimal value) {
        return toPlainString(value, DEFAULT_DECIMAL_PLACES);
    }

    public static String toPlainString(BigDecimal value, int decimalPlaces) {
        return format(value, decimalPlaces).toPlainString();
    }

    public static String toTrimmedString(BigDecimal value) {
        return toTrimmedString(value, DEFAULT_DECIMAL_PLACES);
    }

    public static String toTrimmedString(BigDecimal value, int decimalPlaces) {
        return format(value, decimalPlaces).stripTrailingZeros().toPlainString();
    }
}
