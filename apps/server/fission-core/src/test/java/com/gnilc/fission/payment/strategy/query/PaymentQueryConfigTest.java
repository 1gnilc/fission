package com.gnilc.fission.payment.strategy.query;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentQueryConfigTest {
    @Test
    void diagnosticTextRedactsTheMerchantIdAndSecret() {
        PaymentQueryConfig config = new PaymentQueryConfig(
                "merchant-sensitive",
                "520",
                URI.create("https://provider.test/query"),
                "query-secret");

        assertThat(config.toString())
                .contains("mchId=[REDACTED]")
                .contains("providerChannelCode=520")
                .contains("endpoint=https://provider.test/query")
                .contains("secret=[REDACTED]")
                .doesNotContain("merchant-sensitive")
                .doesNotContain("query-secret");
    }
}
