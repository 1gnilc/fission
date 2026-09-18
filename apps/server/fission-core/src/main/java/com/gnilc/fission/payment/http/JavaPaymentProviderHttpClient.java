package com.gnilc.fission.payment.http;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.config.PaymentProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

import static com.gnilc.fission.payment.PaymentTransactionDataRules.MAX_BYTES;

/** 不跟随重定向，并对超时、响应大小和响应编码实施强约束的 HTTP Adapter。 */
@Component
public class JavaPaymentProviderHttpClient implements PaymentProviderHttpClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(JavaPaymentProviderHttpClient.class);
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
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(properties.getResponseTimeout())
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();
        return execute(request);
    }

    @Override
    public ProviderHttpResponse get(URI endpoint)
            throws PaymentProviderTransportException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(properties.getResponseTimeout())
                .GET()
                .build();
        return execute(request);
    }

    /**
     * 读取有界原始响应后进行严格 UTF-8 解码，不跟随 Provider 重定向。
     * <p>只翻译已识别传输异常并保留原因；线程中断恢复中断标记，普通运行时异常保持原异常。</p>
     */
    private ProviderHttpResponse execute(HttpRequest request)
            throws PaymentProviderTransportException {
        long started = System.nanoTime();
        String phase = "HTTP_SEND";
        Integer status = null;
        try {
            HttpResponse<InputStream> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofInputStream());
            status = response.statusCode();
            phase = "RESPONSE_READ";
            LOGGER.debug("event=payment.http.headers.received method={} endpoint={} httpStatus={}",
                    request.method(), PaymentErrorSanitizer.endpoint(request.uri()), status);
            byte[] body = readBounded(response.body());
            phase = "RESPONSE_DECODE";
            return ProviderHttpResponse.fromBytes(
                    response.statusCode(),
                    body,
                    response.headers().firstValue("Content-Type").orElse(null));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.error("event=payment.http.interrupted method={} endpoint={} phase={} httpStatus={} "
                    + "elapsedMs={} stack={}",
                    request.method(), PaymentErrorSanitizer.endpoint(request.uri()), phase, status,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw new PaymentProviderTransportException(
                    "Payment Provider request was interrupted", exception);
        } catch (HttpTimeoutException exception) {
            LOGGER.error("event=payment.http.timeout method={} endpoint={} phase={} httpStatus={} elapsedMs={} "
                    + "stack={}",
                    request.method(), PaymentErrorSanitizer.endpoint(request.uri()), phase, status,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw new PaymentProviderTransportException(
                    "Payment Provider request timed out", exception);
        } catch (IOException exception) {
            LOGGER.error("event=payment.http.io.failed method={} endpoint={} phase={} httpStatus={} "
                    + "elapsedMs={} stack={}",
                    request.method(), PaymentErrorSanitizer.endpoint(request.uri()), phase, status,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw new PaymentProviderTransportException(
                    "Payment Provider request failed", exception);
        } catch (PaymentProviderTransportException | RuntimeException exception) {
            LOGGER.error("event=payment.http.response.failed method={} endpoint={} phase={} httpStatus={} "
                    + "elapsedMs={} reason={} stack={}",
                    request.method(), PaymentErrorSanitizer.endpoint(request.uri()), phase, status,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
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
