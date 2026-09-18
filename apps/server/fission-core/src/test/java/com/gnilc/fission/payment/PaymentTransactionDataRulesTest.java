package com.gnilc.fission.payment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 以 UTF-8 字节数验证原文边界，区分缺失响应、空响应与不可接受的空请求。 */
class PaymentTransactionDataRulesTest {
    @Test
    void appliesTheLimitToUtf8BytesWithoutTruncating() {
        assertThatNoException().isThrownBy(() ->
                PaymentTransactionDataRules.requireRequest(
                        "a".repeat(PaymentTransactionDataRules.MAX_BYTES)));

        assertThatThrownBy(() -> PaymentTransactionDataRules.requireRequest(
                "界".repeat(PaymentTransactionDataRules.MAX_BYTES / 3 + 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Payment Transaction Request Data is invalid");
    }

    @Test
    void requestMustBeNonEmptyWhileResponseMayBeEmpty() {
        assertThatThrownBy(() ->
                PaymentTransactionDataRules.requireRequest(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                PaymentTransactionDataRules.requireRequest(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatNoException().isThrownBy(() ->
                PaymentTransactionDataRules.requireResponse(""));
    }
}
