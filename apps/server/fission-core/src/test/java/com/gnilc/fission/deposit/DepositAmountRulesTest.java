package com.gnilc.fission.deposit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DepositAmountRulesTest {
    @Test
    void targetAmountAllowsTwoDecimalsAndUsesStorageScale() {
        assertThat(DepositAmountRules.parse("100.12", true).toPlainString())
                .isEqualTo("100.120000");
        assertThatThrownBy(() -> DepositAmountRules.parse("100.123", true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void providerAmountAllowsSixExactDecimals() {
        assertThat(DepositAmountRules.parseProviderAmount(
                "100.123456").toPlainString())
                .isEqualTo("100.123456");
        assertThatThrownBy(() -> DepositAmountRules.parseProviderAmount(
                "100.1234567"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
