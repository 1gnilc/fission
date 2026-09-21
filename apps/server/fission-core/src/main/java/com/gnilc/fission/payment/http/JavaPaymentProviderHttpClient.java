package com.gnilc.fission.payment.http;

import com.gnilc.fission.payment.config.PaymentProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import static com.gnilc.fission.payment.PaymentTransactionDataRules.MAX_BYTES;

/** 不跟随重定向，并对超时、响应大小和响应编码实施强约束的 HTTP Adapter。 */
@Component
public class JavaPaymentProviderHttpClient implements PaymentProviderHttpClient {
    private final HttpClient client;
    private final PaymentProperties properties;

    public JavaPaymentProviderHttpClient(PaymentProperties properties) {
        this.properties = properties;
        this.client = HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    @Override
    public ProviderHttpResponse postForm(
            URI endpoint,
            String body) throws PaymentProviderTransportException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(properties.getResponseTimeout())
                .header("Content-Type",
                        "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();
        return execute(request);
    }

    @Override
    public ProviderHttpResponse postJson(
            URI endpoint,
            String body) throws PaymentProviderTransportException {
        return postJson(endpoint, body, Map.of());
    }

    @Override
    public ProviderHttpResponse postJson(URI endpoint, String body, Map<String, String> headers)
            throws PaymentProviderTransportException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint)
                .timeout(properties.getResponseTimeout())
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        return execute(builder.build());
    }

    @Override
    public ProviderHttpResponse get(URI endpoint)
            throws PaymentProviderTransportException {
        return get(endpoint, Map.of());
    }

    @Override
    public ProviderHttpResponse get(URI endpoint, Map<String, String> headers)
            throws PaymentProviderTransportException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint)
                .timeout(properties.getResponseTimeout()).GET();
        headers.forEach(builder::header);
        return execute(builder.build());
    }

    private ProviderHttpResponse execute(HttpRequest request)
            throws PaymentProviderTransportException {
        try {
            HttpResponse<InputStream> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofInputStream());
            return ProviderHttpResponse.fromBytes(
                    response.statusCode(),
                    readBounded(response.body()),
                    response.headers().firstValue("Content-Type").orElse(null));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderTransportException(
                    "Payment Provider request was interrupted", exception);
        } catch (HttpTimeoutException exception) {
            throw new PaymentProviderTransportException(
                    "Payment Provider request timed out", exception);
        } catch (IOException exception) {
            throw new PaymentProviderTransportException(
                    "Payment Provider request failed", exception);
        }
    }

    private byte[] readBounded(InputStream input)
            throws IOException, PaymentProviderTransportException {
        try (InputStream stream = input;
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = stream.read(buffer)) >= 0) {
                total += read;
                // 超限即停止读取，不能把截断内容冒充为可审计的完整响应。
                if (total > MAX_BYTES) {
                    throw new PaymentProviderTransportException(
                            "Payment Provider response exceeds the 64 KiB limit");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }
}
