package com.gnilc.novum.utils;

import java.math.BigDecimal;

/** Decimal precision rules shared by financial inputs. */
public final class DecimalRules {
    private DecimalRules() {
    }

    public static boolean hasAtMostTwoDecimalPlaces(BigDecimal value) {
        return value != null
                && Math.max(value.stripTrailingZeros().scale(), 0) <= 2;
    }
}
