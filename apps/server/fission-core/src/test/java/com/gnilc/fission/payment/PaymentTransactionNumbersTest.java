package com.gnilc.fission.payment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentTransactionNumbersTest {
    @Test
    void generatedTransactionNumbersUseTheCanonicalTwentyFiveCharacterFormat() {
        String transactionNo = PaymentTransactionNumbers.generate();

        assertThat(transactionNo).hasSize(25).startsWith("PT");
        assertThat(PaymentTransactionNumbers.isValidFormat(transactionNo)).isTrue();
    }

    @Test
    void validationRejectsMalformedOrImpossibleTransactionNumbers() {
        assertThat(PaymentTransactionNumbers.isValidFormat(null)).isFalse();
        assertThat(PaymentTransactionNumbers.isValidFormat("PT20260230010203004000000")).isFalse();
        assertThat(PaymentTransactionNumbers.isValidFormat("pt20260814010203004000000")).isFalse();
        assertThat(PaymentTransactionNumbers.isValidFormat("PT2026081401020300400000")).isFalse();
        assertThat(PaymentTransactionNumbers.isValidFormat("PT20260814010203004000000")).isTrue();
    }
}
