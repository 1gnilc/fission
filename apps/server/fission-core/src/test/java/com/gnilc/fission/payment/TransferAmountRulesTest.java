package com.gnilc.fission.payment;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferAmountRulesTest {
    @Test
    void normalizesWholeTransferAmountsToStorageScale() {
        assertThat(TransferAmountRules.normalize(
                new BigDecimal("100.000000")).toPlainString())
                .isEqualTo("100.000000");
    }

    @Test
    void rejectsNonzeroFractionalTransferAmounts() {
        assertThatThrownBy(() -> TransferAmountRules.normalize(
                new BigDecimal("100.010000")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
