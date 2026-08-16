package com.gnilc.novum.utils;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class DecimalRulesTest {
    @Test
    void acceptsValuesWithAtMostTwoEffectiveDecimalPlaces() {
        assertThat(DecimalRules.hasAtMostTwoDecimalPlaces(new BigDecimal("12"))).isTrue();
        assertThat(DecimalRules.hasAtMostTwoDecimalPlaces(new BigDecimal("12.1"))).isTrue();
        assertThat(DecimalRules.hasAtMostTwoDecimalPlaces(new BigDecimal("12.12"))).isTrue();
        assertThat(DecimalRules.hasAtMostTwoDecimalPlaces(new BigDecimal("12.12000"))).isTrue();
    }

    @Test
    void rejectsValuesWithMoreThanTwoEffectiveDecimalPlaces() {
        assertThat(DecimalRules.hasAtMostTwoDecimalPlaces(new BigDecimal("12.12100"))).isFalse();
        assertThat(DecimalRules.hasAtMostTwoDecimalPlaces(null)).isFalse();
    }
}
