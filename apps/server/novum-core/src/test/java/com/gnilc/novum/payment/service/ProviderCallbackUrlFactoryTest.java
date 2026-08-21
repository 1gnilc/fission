package com.gnilc.novum.payment.service;

import com.gnilc.novum.payment.config.PaymentProperties;
import com.gnilc.novum.payment.entity.enums.PaymentOperation;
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
