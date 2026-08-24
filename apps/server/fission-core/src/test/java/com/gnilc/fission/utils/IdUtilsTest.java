package com.gnilc.fission.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdUtilsTest {
    @Test
    void generatedTransactionNumbersUseTheCanonicalTwentyFiveCharacterFormat() {
        String transactionNo = IdUtils.generateTransactionNo();

        assertThat(transactionNo).hasSize(25).startsWith("PT");
        assertThat(IdUtils.isValidTransactionNo(transactionNo)).isTrue();
    }

    @Test
    void validationRejectsMalformedOrImpossibleTransactionNumbers() {
        assertThat(IdUtils.isValidTransactionNo(null)).isFalse();
        assertThat(IdUtils.isValidTransactionNo("PT20260230010203004000000")).isFalse();
        assertThat(IdUtils.isValidTransactionNo("pt20260814010203004000000")).isFalse();
        assertThat(IdUtils.isValidTransactionNo("PT2026081401020300400000")).isFalse();
        assertThat(IdUtils.isValidTransactionNo("PT20260814010203004000000")).isTrue();
    }
}
