package com.gnilc.fission.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Shared exact storage contract for Platform Currency amounts. */
public final class FinancialAmountRules {
    public static final int STORAGE_SCALE = 6;
    public static final int INTEGER_DIGITS = 17;

    private FinancialAmountRules() {
    }

    /** Pads to the storage scale without permitting monetary rounding. */
    public static BigDecimal normalizeStorage(BigDecimal value) {
        if (!hasAtMostStorageScale(value)) {
            throw new IllegalArgumentException("Invalid financial amount precision");
        }
        return value.setScale(STORAGE_SCALE, RoundingMode.UNNECESSARY);
    }

    public static boolean hasAtMostStorageScale(BigDecimal value) {
        return value != null
                && Math.max(value.stripTrailingZeros().scale(), 0)
                <= STORAGE_SCALE
                && Math.max(value.precision() - value.scale(), 0)
                <= INTEGER_DIGITS;
    }
}
