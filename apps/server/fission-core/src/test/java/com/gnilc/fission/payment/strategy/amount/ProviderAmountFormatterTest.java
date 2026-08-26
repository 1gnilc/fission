package com.gnilc.fission.payment.strategy.amount;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderAmountFormatterTest {
    @Test
    void trimmedFormattingPreservesOnlySignificantAllowedDecimals() {
        assertThat(ProviderAmountFormatter.trimmed(
                new BigDecimal("100.120000"), 2)).isEqualTo("100.12");
        assertThat(ProviderAmountFormatter.trimmed(
                new BigDecimal("100.000000"), 2)).isEqualTo("100");
    }

    @Test
    void fixedFormattingUsesTheProviderScale() {
        assertThat(ProviderAmountFormatter.fixed(
                new BigDecimal("100.000000"), 2)).isEqualTo("100.00");
    }

    @Test
    void providerFormattingNeverRoundsExcessPrecision() {
        assertThatThrownBy(() -> ProviderAmountFormatter.trimmed(
                new BigDecimal("100.123000"), 2))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
