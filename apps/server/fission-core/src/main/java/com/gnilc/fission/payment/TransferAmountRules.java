package com.gnilc.fission.payment;

import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.FinancialAmountRules;

import java.math.BigDecimal;

/** Transfer-owned positive integer amount contract. */
public final class TransferAmountRules {
    private TransferAmountRules() {
    }

    public static BigDecimal normalize(BigDecimal amount) {
        if (!DecimalRules.isPositiveInteger(amount)) {
            throw new IllegalArgumentException("Transfer amount must be a positive integer");
        }
        return FinancialAmountRules.normalizeStorage(amount);
    }
}
