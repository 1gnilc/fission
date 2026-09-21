package com.gnilc.fission.payment.http;

import com.gnilc.fission.payment.config.PaymentProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JavaPaymentProviderHttpClientTest {
    @Test
    void sendsAuthenticationHeadersWithExactJsonAndEmptyGetBody() throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/authenticated", exchange -> {
            received.set(exchange.getRequestMethod() + ":" + exchange.getRequestHeaders().getFirst("X-Signature")
                    + ":" + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try {
            var client = new JavaPaymentProviderHttpClient(new PaymentProperties());
            URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/authenticated");
            String body = " {\"amount\":\"10.5\"}\n";
            client.postJson(endpoint, body, Map.of("X-Signature", "test-signature"));
            assertThat(received.get()).isEqualTo("POST:test-signature:" + body);
            client.get(endpoint, Map.of("X-Signature", "get-signature"));
            assertThat(received.get()).isEqualTo("GET:get-signature:");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void supportsJsonPostAndGetWithoutChangingTheirWireContracts()
            throws Exception {
        AtomicReference<String> methods = new AtomicReference<>("");
        AtomicReference<String> contentType = new AtomicReference<>();
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/json", exchange -> {
            methods.set(methods.get() + exchange.getRequestMethod());
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/query", exchange -> {
            methods.set(methods.get() + "," + exchange.getRequestMethod());
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            JavaPaymentProviderHttpClient client =
                    new JavaPaymentProviderHttpClient(new PaymentProperties());
            String base = "http://127.0.0.1:" + server.getAddress().getPort();

            client.postJson(URI.create(base + "/json"), "{\"value\":1}");
            client.get(URI.create(base + "/query?value=1"));

            assertThat(methods.get()).isEqualTo("POST,GET");
            assertThat(contentType.get())
                    .isEqualTo("application/json; charset=UTF-8");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void postsUtf8FormAndCapturesResponseMetadata() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/payment", exchange -> {
            requestBody.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8));
            byte[] body = "{\"respCode\":\"SUCCESS\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(202, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            JavaPaymentProviderHttpClient client =
                    new JavaPaymentProviderHttpClient(new PaymentProperties());

            ProviderHttpResponse response = client.postForm(
                    URI.create("http://127.0.0.1:"
                            + server.getAddress().getPort()
                            + "/payment"),
                    PaymentProviderFormCodec.encode(
                            Map.of("message", "hello world")));

            assertThat(response.getStatusCode()).isEqualTo(202);
            assertThat(response.getBody()).isEqualTo("{\"respCode\":\"SUCCESS\"}");
            assertThat(response.getContentType())
                    .isEqualTo("application/json; charset=UTF-8");
            assertThat(response.getBodyBytes()).isEqualTo(22);
            assertThat(response.getBodySha256())
                    .isEqualTo("e28eb079c74783a787638f91365f750e4fe0b8db9e0be453f326000604dc5944");
            assertThat(requestBody.get()).isEqualTo("message=hello+world");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsMalformedUtf8InsteadOfPersistingReplacementCharacters()
            throws Exception {
        byte[] rawBody = {(byte) 0xC3, 0x28};
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/payment", exchange -> {
            exchange.sendResponseHeaders(200, rawBody.length);
            exchange.getResponseBody().write(rawBody);
            exchange.close();
        });
        server.start();
        try {
            JavaPaymentProviderHttpClient client =
                    new JavaPaymentProviderHttpClient(new PaymentProperties());

            URI endpoint = URI.create("http://127.0.0.1:"
                    + server.getAddress().getPort() + "/payment");

            assertThatThrownBy(() -> client.postForm(endpoint, ""))
                    .isInstanceOf(PaymentProviderTransportException.class)
                    .hasMessage(
                            "Payment Provider response is not valid UTF-8");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsAnOversizedResponseInsteadOfReturningATruncatedPrefix()
            throws Exception {
        byte[] rawBody = new byte[64 * 1024 + 1];
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/payment", exchange -> {
            exchange.sendResponseHeaders(200, rawBody.length);
            exchange.getResponseBody().write(rawBody);
            exchange.close();
        });
        server.start();
        try {
            JavaPaymentProviderHttpClient client =
                    new JavaPaymentProviderHttpClient(new PaymentProperties());
            URI endpoint = URI.create("http://127.0.0.1:"
                    + server.getAddress().getPort() + "/payment");

            assertThatThrownBy(() -> client.postForm(endpoint, ""))
                    .isInstanceOf(PaymentProviderTransportException.class)
                    .hasMessage(
                            "Payment Provider response exceeds the 64 KiB limit");
        } finally {
            server.stop(0);
        }
    }
}
