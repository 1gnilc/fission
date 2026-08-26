package com.gnilc.fission.payment.entity.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentProviderTest {
    @Test
    void suppayUsesTheStableProtocolValue() {
        assertThat(PaymentProvider.fromValue("suppay"))
                .isSameAs(PaymentProvider.SUPPAY);
        assertThat(PaymentProvider.SUPPAY.getValue()).isEqualTo("suppay");
    }

    @Test
    void shpayUsesTheStableProtocolValue() {
        assertThat(PaymentProvider.fromValue("shpay"))
                .isSameAs(PaymentProvider.SHPAY);
        assertThat(PaymentProvider.SHPAY.getValue()).isEqualTo("shpay");
    }
}
