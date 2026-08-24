package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.config.PaymentProperties;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderCallbackUrlFactoryTest {

    @Test
    void callbackBaseFragmentDoesNotAffectTheGeneratedHttpRoute() {
        PaymentProperties properties = new PaymentProperties();
        properties.setCallbackBaseUrl(
                URI.create("https://api.example.test/base#client-route"));
        ProviderCallbackUrlFactory factory =
                new ProviderCallbackUrlFactory(properties);

        URI result = factory.create(
                PaymentOperation.COLLECTION,
                "PT20260820135042199142682");

        assertThat(result).isEqualTo(URI.create(
                "https://api.example.test/base/provider-callback/collection/"
                        + "PT20260820135042199142682"));
    }
}
