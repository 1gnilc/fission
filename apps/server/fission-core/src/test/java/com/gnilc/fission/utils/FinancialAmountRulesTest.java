package com.gnilc.fission.utils;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FinancialAmountRulesTest {
    @Test
    void normalizeStoragePreservesSixDecimalPlacesExactly() {
        BigDecimal normalized = FinancialAmountRules.normalizeStorage(
                new BigDecimal("100.123456"));

        assertThat(normalized).isEqualByComparingTo("100.123456");
        assertThat(normalized.scale()).isEqualTo(6);
    }

    @Test
    void normalizeStoragePadsAmountsWithFewerDecimalPlaces() {
        BigDecimal normalized = FinancialAmountRules.normalizeStorage(
                new BigDecimal("100.12"));

        assertThat(normalized.toPlainString()).isEqualTo("100.120000");
    }

    @Test
    void normalizeStorageRejectsASeventhNonzeroDecimalPlace() {
        assertThatThrownBy(() -> FinancialAmountRules.normalizeStorage(
                new BigDecimal("100.1234567")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void normalizeStorageRejectsAnEighteenthIntegerDigit() {
        assertThatThrownBy(() -> FinancialAmountRules.normalizeStorage(
                new BigDecimal("100000000000000000")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
