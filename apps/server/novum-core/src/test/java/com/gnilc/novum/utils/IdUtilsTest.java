package com.gnilc.novum.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdUtilsTest {
    @Test
    void generatedTransactionIdsUseTheCanonicalTwentyFiveCharacterFormat() {
        String txnId = IdUtils.generateTxnId();

        assertThat(txnId).hasSize(25).startsWith("PT");
        assertThat(IdUtils.isValidTxnId(txnId)).isTrue();
    }

    @Test
    void validationRejectsMalformedOrImpossibleTransactionIds() {
        assertThat(IdUtils.isValidTxnId(null)).isFalse();
        assertThat(IdUtils.isValidTxnId("PT20260230010203004000000")).isFalse();
        assertThat(IdUtils.isValidTxnId("pt20260814010203004000000")).isFalse();
        assertThat(IdUtils.isValidTxnId("PT2026081401020300400000")).isFalse();
        assertThat(IdUtils.isValidTxnId("PT20260814010203004000000")).isTrue();
    }
}
