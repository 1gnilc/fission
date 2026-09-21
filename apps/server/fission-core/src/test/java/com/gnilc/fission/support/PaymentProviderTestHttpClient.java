package com.gnilc.fission.support;

import com.gnilc.fission.payment.config.PaymentProperties;
import com.gnilc.fission.payment.http.JavaPaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.net.URI;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Routes documented Provider destinations to the owning test's real HTTP server. */
public final class PaymentProviderTestHttpClient extends JavaPaymentProviderHttpClient {
    private volatile UnaryOperator<URI> route = endpoint -> {
        throw new AssertionError("The test has not configured a Provider HTTP route");
    };

    public PaymentProviderTestHttpClient(PaymentProperties properties) {
        super(properties);
    }

    public void routeTo(UnaryOperator<URI> route) {
        this.route = route;
    }

    @Override
    public ProviderHttpResponse postForm(URI endpoint, String body) throws PaymentProviderTransportException {
        return super.postForm(route.apply(endpoint), body);
    }

    @Override
    public ProviderHttpResponse postJson(URI endpoint, String body, Map<String, String> headers)
            throws PaymentProviderTransportException {
        return super.postJson(route.apply(endpoint), body, headers);
    }

    @Override
    public ProviderHttpResponse get(URI endpoint, Map<String, String> headers) throws PaymentProviderTransportException {
        return super.get(route.apply(endpoint), headers);
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Configuration {
        @Bean
        @Primary
        PaymentProviderTestHttpClient paymentProviderTestHttpClient(PaymentProperties properties) {
            return new PaymentProviderTestHttpClient(properties);
        }
    }
}
