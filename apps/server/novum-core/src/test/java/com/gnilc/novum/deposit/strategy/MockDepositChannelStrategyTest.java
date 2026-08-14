package com.gnilc.novum.deposit.strategy;

import com.gnilc.novum.deposit.config.PaymentProperties;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockDepositChannelStrategyTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void initiatePostsTheConfirmedContractAndReturnsProviderUrl() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/initiate", exchange -> {
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"url\":\"https://provider.test/pay/123\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        MockDepositChannelStrategy strategy = strategy();
        DepositChannelBo channel = channel(gateway());

        DepositInitiateResult result = strategy.initiate(channel, deposit(), transaction());

        assertThat(result.payUrl()).isEqualTo("https://provider.test/pay/123");
        assertThat(body.get()).contains(
                "\"txnId\":\"PT20260814010203004000000\"",
                "\"amount\":\"3000.00\"",
                "\"redirectUrl\":\"https://mobile.example.test/return\"",
                "\"callbackUrl\":\"https://api.example.test/api/payment/callback/PT20260814010203004000000\"");
    }

    @Test
    void nonSuccessResponseIsNotRetried() throws IOException {
        AtomicInteger requests = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/initiate", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.start();
        MockDepositChannelStrategy strategy = strategy();

        assertThatThrownBy(() -> strategy.initiate(
                channel(gateway()), deposit(), transaction()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(requests).hasValue(1);
    }

    @Test
    void supportRequiresExactMockCodeAndHttpGateway() {
        MockDepositChannelStrategy strategy = strategy();

        assertThat(strategy.supportsInitiate(channel("https://provider.test"), deposit()))
                .isTrue();
        assertThat(strategy.supportsInitiate(channel("not-a-url"), deposit())).isFalse();
        DepositChannelBo different = channel("https://provider.test");
        different.setCode("mock");
        assertThat(strategy.supportsInitiate(different, deposit())).isFalse();
    }

    private MockDepositChannelStrategy strategy() {
        PaymentProperties properties = new PaymentProperties();
        properties.setConnectTimeout(Duration.ofSeconds(5));
        properties.setResponseTimeout(Duration.ofSeconds(15));
        return new MockDepositChannelStrategy(properties);
    }

    private String gateway() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/initiate";
    }

    private DepositChannelBo channel(String gateway) {
        DepositChannelBo channel = new DepositChannelBo();
        channel.setCode("MOCK");
        channel.setGateway(gateway);
        return channel;
    }

    private DepositBo deposit() {
        DepositBo deposit = new DepositBo();
        deposit.setPrincipal(new BigDecimal("3000.00"));
        return deposit;
    }

    private PaymentTransactionBo transaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setTxnId("PT20260814010203004000000");
        transaction.setRedirectUrl("https://mobile.example.test/return");
        transaction.setCallbackUrl(
                "https://api.example.test/api/payment/callback/PT20260814010203004000000");
        return transaction;
    }
}
