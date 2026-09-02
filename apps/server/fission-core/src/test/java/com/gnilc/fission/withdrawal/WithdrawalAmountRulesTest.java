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

    @Test
    void feeCalculationDistinguishesAmountAndRateContractFailures() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> WithdrawalAmountRules.calculateFee(
                        new BigDecimal("1000.01"), new BigDecimal("10")))
                .withMessage(
                        "Withdrawal Fee Amount must be a positive whole NGN amount");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> WithdrawalAmountRules.calculateFee(
                        new BigDecimal("1000"), null))
                .withMessage("Withdrawal Fee Rate is missing");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> WithdrawalAmountRules.calculateFee(
                        new BigDecimal("1000"), new BigDecimal("-0.01")))
                .withMessage("Withdrawal Fee Rate must not be negative");
    }
}
