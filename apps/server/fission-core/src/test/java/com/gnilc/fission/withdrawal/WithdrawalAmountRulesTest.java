package com.gnilc.fission.withdrawal;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class WithdrawalAmountRulesTest {
    @Test
    void acceptsZeroFractionFormsAndNormalizesThemToWholeUnits() {
        assertThat(WithdrawalAmountRules.parse("1000"))
                .isEqualTo(new BigDecimal("1000"));
        assertThat(WithdrawalAmountRules.parse("1000.0"))
                .isEqualTo(new BigDecimal("1000"));
        assertThat(WithdrawalAmountRules.parse("1000.00"))
                .isEqualTo(new BigDecimal("1000"));
        assertThat(WithdrawalAmountRules.parse("1000.00000"))
                .isEqualTo(new BigDecimal("1000"));
    }

    @Test
    void rejectsNonZeroFractionalAndNonPositiveAmounts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> WithdrawalAmountRules.parse("1000.01"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> WithdrawalAmountRules.parse("0.00"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> WithdrawalAmountRules.parse("-1"));
    }

    @Test
    void roundsTheFeeToWholeUnitsBeforeCalculatingTheTransferAmount() {
        BigDecimal amount = WithdrawalAmountRules.parse("1000.00");

        assertThat(WithdrawalAmountRules.calculateFee(
                amount, new BigDecimal("30.001")))
                .isEqualTo(new BigDecimal("300"));
        assertThat(WithdrawalAmountRules.calculateFee(
                amount, new BigDecimal("30.05")))
                .isEqualTo(new BigDecimal("301"));
    }
}
