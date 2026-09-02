package com.gnilc.fission.payment.strategy.initiation;

import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import org.springframework.stereotype.Component;

import java.net.URI;

/**
 * Executes one Provider initiation exchange while preserving its audit order.
 */
@Component
public final class ProviderInitiationExchange {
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
            String transactionNo,
            URI endpoint,
            String encodedRequest)
            throws PaymentInitiationUncertainException {
        return execute(transactionNo, endpoint, encodedRequest, false);
    }

    public ProviderHttpResponse executeJson(
            String transactionNo,
            URI endpoint,
            String requestBody)
            throws PaymentInitiationUncertainException {
        return execute(transactionNo, endpoint, requestBody, true);
    }

    private ProviderHttpResponse execute(
            String transactionNo,
            URI endpoint,
            String requestBody,
            boolean json)
            throws PaymentInitiationUncertainException {
        initiationRecorder.recordRequest(transactionNo, requestBody);
        ProviderHttpResponse response;
        try {
            response = json
                    ? httpClient.postJson(endpoint, requestBody)
                    : httpClient.postForm(endpoint, requestBody);
        } catch (PaymentProviderTransportException exception) {
            throw new PaymentInitiationUncertainException(
                    "INITIATION_TRANSPORT_FAILURE", exception);
        }
        if (response == null) {
            throw new PaymentInitiationUncertainException(
                    "Provider initiation HTTP response is missing", null);
        }
        if (response.getBody() == null) {
            throw new PaymentInitiationUncertainException(
                    "Provider initiation HTTP response body is missing", null);
        }
        initiationRecorder.recordResponse(transactionNo, response.getBody());
        if (response.getStatusCode() < 200
                || response.getStatusCode() >= 300) {
            throw new PaymentInitiationUncertainException(
                    "Provider initiation HTTP status is not successful", null);
        }
        return response;
    }
}
