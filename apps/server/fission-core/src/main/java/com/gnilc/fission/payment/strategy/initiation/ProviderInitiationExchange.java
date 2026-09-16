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

/**
 * Executes one Provider initiation exchange while preserving its audit order.
 */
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
     * Persists Request Data before Provider I/O and Response Data before the
     * caller is allowed to parse or verify it.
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
