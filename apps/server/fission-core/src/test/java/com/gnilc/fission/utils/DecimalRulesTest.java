package com.gnilc.fission.utils;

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

    @Test
    void recognizesPositiveIntegersAcrossSupportedNumberInputs() {
        assertThat(DecimalRules.isPositiveInteger("1000")).isTrue();
        assertThat(DecimalRules.isPositiveInteger("1000.00")).isTrue();
        assertThat(DecimalRules.isPositiveInteger(new BigDecimal("1000.00"))).isTrue();
        assertThat(DecimalRules.isPositiveInteger(1000.0D)).isTrue();
        assertThat(DecimalRules.isPositiveInteger(1000L)).isTrue();
    }

    @Test
    void rejectsNonPositiveFractionalAndNonFiniteValuesAsPositiveIntegers() {
        assertThat(DecimalRules.isPositiveInteger("1000.01")).isFalse();
        assertThat(DecimalRules.isPositiveInteger("invalid")).isFalse();
        assertThat(DecimalRules.isPositiveInteger(BigDecimal.ZERO)).isFalse();
        assertThat(DecimalRules.isPositiveInteger(new BigDecimal("-1"))).isFalse();
        assertThat(DecimalRules.isPositiveInteger(Double.NaN)).isFalse();
        assertThat(DecimalRules.isPositiveInteger(Double.POSITIVE_INFINITY)).isFalse();
    }

    @Test
    void normalizesPositiveIntegersWithoutFractionalScale() {
        assertThat(DecimalRules.normalizePositiveInteger(
                new BigDecimal("1000.00"))).isEqualTo(new BigDecimal("1000"));
    }
}
