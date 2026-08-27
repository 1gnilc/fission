package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentBankRoutingTest {
    @Test
    void exposesProviderSpecificCodesWithoutAllowingMutation() {
        Map<PaymentProvider, String> codes = new LinkedHashMap<>();
        codes.put(PaymentProvider.NEKPAY, "NGR044");
        codes.put(PaymentProvider.SUPPAY, "044");
        PaymentBankRouting routing = new PaymentBankRouting(
                9L, "Access Bank", codes);

        codes.put(PaymentProvider.NEKPAY, "changed");

        assertThat(routing.getPaymentBankId()).isEqualTo(9L);
        assertThat(routing.getBankName()).isEqualTo("Access Bank");
        assertThat(routing.supports(PaymentProvider.NEKPAY)).isTrue();
        assertThat(routing.supports(PaymentProvider.WATCHPAY)).isFalse();
        assertThat(routing.requireProviderBankCode(PaymentProvider.NEKPAY))
                .isEqualTo("NGR044");
        assertThat(routing.getProviderBankCodes())
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        PaymentProvider.NEKPAY, "NGR044",
                        PaymentProvider.SUPPAY, "044"));
        assertThatThrownBy(() -> routing.getProviderBankCodes()
                .put(PaymentProvider.WATCHPAY, "NGR044"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> routing.requireProviderBankCode(
                PaymentProvider.WATCHPAY))
                .isInstanceOfSatisfying(
                        PaymentBankRoutingException.class,
                        exception -> {
                            assertThat(exception.getPaymentBankId()).isEqualTo(9L);
                            assertThat(exception.getProvider())
                                    .isEqualTo(PaymentProvider.WATCHPAY);
                        });
    }
}
