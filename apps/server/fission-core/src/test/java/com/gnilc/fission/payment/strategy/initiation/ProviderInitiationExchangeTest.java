package com.gnilc.fission.payment.strategy.initiation;

import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProviderInitiationExchangeTest {
    private static final String TRANSACTION_NO =
            "PT20260825010203000000000";
    private static final URI ENDPOINT =
            URI.create("https://provider.test/initiate");
    private static final String REQUEST_DATA = "amount=10&sign=abc";

    @Test
    void successfulExchangeAuditsRequestBeforeIoAndResponseBeforeReturn()
            throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        ProviderHttpResponse response = ProviderHttpResponse.fromBytes(
                200,
                "{\"code\":\"SUCCESS\"}"
                        .getBytes(StandardCharsets.UTF_8),
                "application/json");
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA))
                .thenReturn(response);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        ProviderHttpResponse result = exchange.execute(
                TRANSACTION_NO, ENDPOINT, REQUEST_DATA);

        assertThat(result).isSameAs(response);
        InOrder order = inOrder(recorder, httpClient);
        order.verify(recorder).recordRequest(TRANSACTION_NO, REQUEST_DATA);
        order.verify(httpClient).postForm(ENDPOINT, REQUEST_DATA);
        order.verify(recorder).recordResponse(
                TRANSACTION_NO, response.getBody());
    }

    @Test
    void requestAuditFailurePreventsProviderIo() {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        IllegalStateException failure =
                new IllegalStateException("database unavailable");
        doThrow(failure).when(recorder)
                .recordRequest(TRANSACTION_NO, REQUEST_DATA);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isSameAs(failure);

        verifyNoInteractions(httpClient);
    }

    @Test
    void nonSuccessfulHttpResponseIsAuditedBeforeBecomingUncertain()
            throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        ProviderHttpResponse response = ProviderHttpResponse.fromBytes(
                503,
                "temporarily unavailable".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA))
                .thenReturn(response);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage(
                        "Provider initiation HTTP status is not successful");

        verify(recorder).recordResponse(
                TRANSACTION_NO, response.getBody());
    }

    @Test
    void transportFailureIsUncertainAfterRequestAudit() throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA)).thenThrow(
                new PaymentProviderTransportException(
                        "transport unavailable"));
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage("INITIATION_TRANSPORT_FAILURE");

        verify(recorder).recordRequest(TRANSACTION_NO, REQUEST_DATA);
        verify(recorder, never()).recordResponse(anyString(), anyString());
    }

    @Test
    void missingResponseIsDistinguishedFromAMissingBody() throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA)).thenReturn(null);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage("Provider initiation HTTP response is missing");

        verify(recorder, never()).recordResponse(anyString(), anyString());
    }

    @Test
    void missingResponseBodyIsUncertainAndCannotBeAudited() throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA)).thenReturn(
                ProviderHttpResponse.fromBytes(
                        200, null, "application/json"));
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage(
                        "Provider initiation HTTP response body is missing");

        verify(recorder, never()).recordResponse(anyString(), anyString());
    }
}
