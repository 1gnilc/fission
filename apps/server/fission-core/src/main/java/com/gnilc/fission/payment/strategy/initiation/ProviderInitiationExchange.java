package com.gnilc.fission.payment.strategy.initiation;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** 执行一次 Provider 发起交换，强制请求先审计、响应先保存，再交给调用方解析验签。 */
@Component
public final class ProviderInitiationExchange {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProviderInitiationExchange.class);

    private final PaymentProviderHttpClient httpClient;
    private final PaymentInitiationRecorder initiationRecorder;

    public ProviderInitiationExchange(
            PaymentProviderHttpClient httpClient,
            PaymentInitiationRecorder initiationRecorder) {
        this.httpClient = httpClient;
        this.initiationRecorder = initiationRecorder;
    }

    /**
     * 在 Provider I/O 前保存请求，在返回调用方前保存完整响应原文。
     * <p>传输失败或不足以建立可信结论的 HTTP 响应使用不确定异常；请求和响应的存储异常原样传播。</p>
     */
    public ProviderHttpResponse execute(
            PaymentProvider provider,
            PaymentOperation operation,
            String transactionNo,
            URI endpoint,
            String encodedRequest)
            throws PaymentInitiationUncertainException {
        return execute(provider, operation, transactionNo, endpoint, encodedRequest, false);
    }

    /** 使用 JSON 发送格式执行同一审计顺序；HTTP 成功本身不表示 Provider 业务已成功。 */
    public ProviderHttpResponse executeJson(
            PaymentProvider provider,
            PaymentOperation operation,
            String transactionNo,
            URI endpoint,
            String requestBody)
            throws PaymentInitiationUncertainException {
        return execute(provider, operation, transactionNo, endpoint, requestBody, true);
    }

    private ProviderHttpResponse execute(
            PaymentProvider provider,
            PaymentOperation operation,
            String transactionNo,
            URI endpoint,
            String requestBody,
            boolean json)
            throws PaymentInitiationUncertainException {
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        String target = PaymentErrorSanitizer.endpoint(endpoint);
        String phase = "REQUEST_SAVE";
        long started = System.nanoTime();
        long httpStarted = 0;
        try {
            LOGGER.debug("event=payment.request.save.started provider={} operation={} transactionNo={} phase={}",
                    provider, operation, reference, phase);
            // 请求审计失败时不得外呼；独立事务保存成功后，后续协议失败不会抹去本次请求证据。
            initiationRecorder.recordRequest(transactionNo, requestBody);
            LOGGER.debug("event=payment.request.saved provider={} operation={} transactionNo={} requestBytes={}",
                    provider, operation, reference,
                    requestBody == null ? 0 : requestBody.getBytes(StandardCharsets.UTF_8).length);
            phase = "HTTP_EXCHANGE";
            LOGGER.info("event=payment.http.started provider={} operation={} transactionNo={} phase=HTTP_SEND "
                    + "method=POST endpoint={} format={}",
                    provider, operation, reference, target, json ? "JSON" : "FORM");
            httpStarted = System.nanoTime();
            ProviderHttpResponse response = json
                    ? httpClient.postJson(endpoint, requestBody)
                    : httpClient.postForm(endpoint, requestBody);
            phase = "HTTP_RECEIVE";
            if (response == null) {
                throw new PaymentInitiationUncertainException(
                        "Provider initiation HTTP response is missing", null);
            }
            LOGGER.info("event=payment.http.completed provider={} operation={} transactionNo={} phase={} "
                    + "httpStatus={} contentType={} responseBytes={} responseSha256={} elapsedMs={}",
                    provider, operation, reference, phase, response.getStatusCode(),
                    PaymentErrorSanitizer.sanitize(response.getContentType(), "missing"),
                    response.getBodyBytes(), response.getBodySha256(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - httpStarted));
            if (response.getBody() == null) {
                throw new PaymentInitiationUncertainException(
                        "Provider initiation HTTP response body is missing", null);
            }
            phase = "RESPONSE_SAVE";
            LOGGER.debug("event=payment.response.save.started provider={} operation={} transactionNo={} phase={}",
                    provider, operation, reference, phase);
            // 先保存尚未验签的响应原文，非成功 HTTP 状态也需要保留这份交换证据。
            initiationRecorder.recordResponse(transactionNo, response.getBody());
            LOGGER.debug("event=payment.response.saved provider={} operation={} transactionNo={}",
                    provider, operation, reference);
            phase = "HTTP_STATUS_CHECK";
            if (response.getStatusCode() < 200 || response.getStatusCode() >= 300) {
                LOGGER.warn("event=payment.http.status.invalid provider={} operation={} transactionNo={} "
                        + "phase={} httpStatus={}",
                        provider, operation, reference, phase, response.getStatusCode());
                throw new PaymentInitiationUncertainException(
                        "Provider initiation HTTP status is not successful: " + response.getStatusCode(), null);
            }
            return response;
        } catch (PaymentProviderTransportException exception) {
            LOGGER.error("event=payment.http.failed provider={} operation={} transactionNo={} phase={} "
                    + "endpoint={} elapsedMs={} reason={} stack={}",
                    provider, operation, reference, phase, target,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - httpStarted),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw new PaymentInitiationUncertainException("INITIATION_TRANSPORT_FAILURE", exception);
        } catch (PaymentInitiationUncertainException exception) {
            LOGGER.warn("event=payment.exchange.failed provider={} operation={} transactionNo={} phase={} "
                    + "elapsedMs={} reason={} stack={}",
                    provider, operation, reference, phase,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.exchange.failed provider={} operation={} transactionNo={} phase={} "
                    + "elapsedMs={} reason={} stack={}",
                    provider, operation, reference, phase,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }
}
